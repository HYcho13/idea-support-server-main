#!/usr/bin/env python3
"""표준국어대사전 Open API로 카테고리별 단어 후보를 모으고, 검토한 단어를 Liquibase 시드로 만든다.

  collect  STDICT_API_KEY 환경변수 필요. data/stdict/candidates.csv 작성 (사람이 검토할 후보)
  sql      data/stdict/approved.csv(category,word)를 읽어 db/v4/001-stdict-words.sql 작성 (키 불필요)

API: https://kdict.korean.go.kr/standard/openapi/openApiInfo.do
단어는 실행할 때마다 가져오지 않고 미리 모아 DB에 넣는다. 다시 뽑기 응답 속도(0.5초 목표)와 부하 테스트를
외부 사이트에 의존시키지 않기 위해서다.
"""
import concurrent.futures
import csv
import http.client
import json
import os
import re
import sys
import time
import unicodedata
import urllib.parse
import urllib.request
import uuid

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DATA = os.path.join(ROOT, "data", "stdict")
SEED = os.path.join(ROOT, "src", "main", "resources", "db", "v2", "002-seed.sql")
OUT_SQL = os.path.join(ROOT, "src", "main", "resources", "db", "v4", "001-stdict-words.sql")
API = "https://kdict.korean.go.kr/standard/api/search.do"

# 카테고리 → 기존 시드의 name_key, keywords, 표준국어대사전 전문 분야 코드
CATEGORIES = {
    "food": {"name_key": "음식개발", "keywords": "음식 개발 음식 요리 캠핑 간단한 도시락 재료", "cat": "42"},  # 식품
    "program": {"name_key": "프로그램개발", "keywords": "프로그램 개발 프로그램 앱 소프트웨어 서비스 개발", "cat": "49"},  # 정보·통신
    "contest": {"name_key": "공모전주제선정", "keywords": "공모전 사회 문제 해결 공익 주제 공모전 주제선정", "cat": "12,17,22"},  # 복지·사회 일반·환경
}
# 검색 시작 음절: 자주 쓰는 첫 음절로 나눠 검색한다 (API는 검색어가 필수이고 한 검색어당 최대 1,000건).
SYLLABLES = list("가간감강개거건게경계고공과관교구국권규그기나난내노누다단대도동두드라레로리마만매메모무문미바반배버보부분비사산상새서선설성세소수스시신아안애야어언에여연영오온요우운원유음의이인일자장재전정제조주중지차창채처천체초추치카커코크타탐태터토통트파판패페포표프피하한해행허호화회후휴")
# 뜻풀이에 이런 말이 있으면 아이디어 단어로 쓰지 않는다 (비속어·옛말·방언·위험 주제 등)
BLOCKED_DEFINITION = re.compile(r"속되게|낮잡아|비속|은어|욕으로|옛말|방언|북한어|성적|성행위|성기|음란|자살|살해|시체|죽이|마약|도박|폭탄|무기|총기|군사|병명|질환|증상|감염")
BLOCKED_WORDS = {"마약", "도박", "폭탄", "자살", "담배", "소주", "맥주", "양주", "음주"}
HANGUL = re.compile(r"^[가-힣]{2,3}$")


def key(text):
    return unicodedata.normalize("NFKC", text).strip().lower().replace(" ", "")


def existing_words():
    with open(SEED, encoding="utf-8") as f:
        return set(re.findall(r"INSERT INTO words\(id,text,text_key,keywords\) VALUES\('[^']+','[^']+','([^']+)'", f.read()))


def senses(item):
    s = item.get("sense") or []
    return s if isinstance(s, list) else [s]


def search(api_key, q, cat, start, method="start"):
    params = {"key": api_key, "q": q, "req_type": "json", "start": start, "num": 100, "advanced": "y",
              "target": 1, "method": method, "type1": "word", "pos": 1, "cat": cat, "letter_s": 2, "letter_e": 3}
    url = f"{API}?{urllib.parse.urlencode(params)}"
    # 응답이 5초 안팎으로 느리고 가끔 끊겨서 30초 제한 + 3번까지 다시 시도한다.
    for attempt in range(3):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": "idea-support-word-collector"}), timeout=30) as r:
                body = r.read().decode("utf-8")
            break
        except (OSError, http.client.HTTPException):
            if attempt == 2:
                raise
            time.sleep(2 * (attempt + 1))
    if not body.strip():
        return {}
    data = json.loads(body)
    if "error" in data:
        raise SystemExit(f"API error {data['error'].get('error_code')}: {data['error'].get('message')}")
    return data.get("channel", {})


def pages(api_key, q, cat, method):
    """한 검색어의 결과를 100개씩 최대 1,000개까지 모은다."""
    items, start = [], 1
    while start <= 1000:
        chunk = search(api_key, q, cat, start, method).get("item") or []
        items += chunk
        if len(chunk) < 100:
            break
        start += 100
    return items


def collect():
    sys.stdout.reconfigure(line_buffering=True)
    api_key = os.environ.get("STDICT_API_KEY", "").strip()
    if not re.fullmatch(r"[0-9A-Fa-f]{32}", api_key):
        raise SystemExit("STDICT_API_KEY(32자리 16진수)가 필요합니다.")
    have, rows, calls = existing_words(), {}, 0
    # 연결 확인: 응답이 없으면 수백 번 기다리지 않고 바로 멈춘다 (해외 실행 환경에서 막힐 수 있음).
    started = time.time()
    try:
        probe = search(api_key, "나무", "0", 1)
    except Exception as failure:
        raise SystemExit(f"표준국어대사전 API에 연결하지 못했습니다 ({time.time() - started:.1f}초): {failure}")
    print(f"연결 확인 {time.time() - started:.1f}초, '나무' 검색 {probe.get('total', 0)}건")
    def keep(category, item):
        word = re.sub(r"[-^ ]", "", str(item.get("word", "")))
        first = (senses(item) or [{}])[0]
        definition = str(first.get("definition", "")).strip()
        if not HANGUL.match(word) or key(word) in have or word in BLOCKED_WORDS:
            return
        if first.get("type", "일반어") != "일반어" or BLOCKED_DEFINITION.search(definition):
            return
        rows.setdefault((category, word), definition)

    for category, conf in CATEGORIES.items():
        # 분야 전체를 와일드카드로 먼저 받아 보고, 안 되면 첫 음절별 검색으로 나눈다. 6개씩 동시에 요청한다.
        try:
            items = pages(api_key, "*", conf["cat"], "wildcard")
        except (OSError, http.client.HTTPException, SystemExit):
            items = []
        mode = f"와일드카드 {len(items)}건"
        if len(items) < 1000:
            with concurrent.futures.ThreadPoolExecutor(6) as pool:
                for found in pool.map(lambda q: pages(api_key, q, conf["cat"], "start"), SYLLABLES):
                    items += found
            mode += f" + 음절별 {len(SYLLABLES)}개 검색"
        for item in items:
            keep(category, item)
        print(f"{category}: {sum(1 for c, _ in rows if c == category)}개 후보 ({mode}, 받은 항목 {len(items)}개)")
    os.makedirs(DATA, exist_ok=True)
    path = os.path.join(DATA, "candidates.csv")
    with open(path, "w", encoding="utf-8", newline="") as f:
        w = csv.writer(f)
        w.writerow(["category", "word", "definition"])
        for (category, word), definition in sorted(rows.items()):
            w.writerow([category, word, definition])
    print(f"{path}: {len(rows)}개")
    summary = os.environ.get("GITHUB_STEP_SUMMARY")
    if summary:
        with open(summary, "a", encoding="utf-8") as f:
            f.write(f"## 표준국어대사전 단어 후보\n\n\n| 카테고리 | 후보 수 | 예시 |\n| --- | ---: | --- |\n")
            for category in CATEGORIES:
                words = [wd for c, wd in sorted(rows) if c == category]
                f.write(f"| {category} | {len(words)} | {', '.join(words[:15])} |\n")


def sql():
    path = os.path.join(DATA, "approved.csv")
    with open(path, encoding="utf-8") as f:
        approved = [(r["category"].strip(), r["word"].strip()) for r in csv.DictReader(f) if r.get("word", "").strip()]
    have = existing_words()
    lines = ["--liquibase formatted sql", "--changeset idea-support:seed-stdict-words-v1",
             "-- 표준국어대사전 Open API 후보(scripts/stdict_words.py collect) 중 팀이 검토한 단어 (data/stdict/approved.csv)"]
    seen = set()
    for category, word in approved:
        conf = CATEGORIES[category]
        k = key(word)
        if not HANGUL.match(word) or (category, k) in seen:
            continue
        seen.add((category, k))
        if k not in have:
            wid = uuid.uuid5(uuid.NAMESPACE_URL, f"idea-support:word:{k}")
            lines.append(f"INSERT INTO words(id,text,text_key,keywords) VALUES('{wid}','{word}','{k}','{conf['keywords']}') ON DUPLICATE KEY UPDATE id=id;")
            have.add(k)
        cid = uuid.uuid5(uuid.NAMESPACE_URL, f"idea-support:category-word:{conf['name_key']}:{k}")
        lines.append(f"INSERT INTO category_words(id,category_id,word_id,score) SELECT '{cid}',c.id,w.id,1 FROM categories c JOIN words w ON w.text_key='{k}' WHERE c.name_key='{conf['name_key']}' ON DUPLICATE KEY UPDATE id=category_words.id;")
    os.makedirs(os.path.dirname(OUT_SQL), exist_ok=True)
    with open(OUT_SQL, "w", encoding="utf-8") as f:
        f.write("\n".join(lines) + "\n")
    print(f"{OUT_SQL}: {len(seen)}개 단어 연결")


if __name__ == "__main__":
    {"collect": collect, "sql": sql}.get(sys.argv[1] if len(sys.argv) > 1 else "", lambda: sys.exit(__doc__))()
