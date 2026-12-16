#!/usr/bin/env python3
"""한국어기초사전 Open API로 쉬운 단어 후보를 모은다 (표준국어대사전 후보에 동음이의어·어려운 한자어가 많아서).

  collect  KRDICT_API_KEY 환경변수 필요. data/krdict/candidates.csv 작성 (사람이 검토할 후보)

API: https://krdict.korean.go.kr/openApi/openApiInfo
거르는 기준
  1. 어휘 등급: 초급·중급만 (word_grade)
  2. 원어: 한자가 섞인 원어(한자어)는 뺀다. 고유어(원어 없음)와 외래어는 남긴다 (origin)
  3. 동음이의어: 대표 뜻풀이(sup_no 0 또는 1)만 쓴다 (sup_no)
카테고리 분류, 금지어, 기존 단어 제외는 표준국어대사전 수집기(stdict_words.py)와 같은 규칙을 쓴다.
"""
import csv
import http.client
import os
import re
import sys
import time
import urllib.parse
import urllib.request
import xml.etree.ElementTree as ET

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from stdict_words import BLOCKED_DEFINITION, BLOCKED_WORDS, CATEGORIES, HANGUL, ROOT, SYLLABLES, existing_words, key  # noqa: E402

DATA = os.path.join(ROOT, "data", "krdict")
API = "https://krdict.korean.go.kr/api/search"
GRADES = {"초급", "중급"}
DELAY = float(os.environ.get("KRDICT_DELAY", "0.5"))
HANJA = re.compile(r"[㐀-鿿豈-﫿]")


def search(api_key, q, level, start):
    params = {"key": api_key, "q": q, "part": "word", "sort": "dict", "start": start, "num": 100, "advanced": "y",
              "target": 1, "method": "start", "type1": "word", "pos": 1, "level": level, "letter_s": 2, "letter_e": 3}
    url = f"{API}?{urllib.parse.urlencode(params)}"
    # 동시에 여러 요청을 보내면 사전 서버가 응답을 끊는다(WinError 10060). 한 번에 하나씩, 간격을 두고 보낸다.
    for attempt in range(5):
        time.sleep(DELAY)
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": "idea-support-word-collector"}), timeout=30) as r:
                body = r.read()
            break
        except (OSError, http.client.HTTPException):
            if attempt == 4:
                raise
            time.sleep(5 * (attempt + 1))
    root = ET.fromstring(body)
    if root.tag == "error":
        raise SystemExit(f"API error {root.findtext('error_code')}: {root.findtext('message')}")
    return root.findall("item")


def pages(api_key, q, level):
    items, start = [], 1
    while start <= 1000:
        try:
            chunk = search(api_key, q, level, start)
        except (OSError, http.client.HTTPException) as failure:
            print(f"  건너뜀: '{q}' {level} {start}번부터 ({failure})")
            break
        items += chunk
        if len(chunk) < 100:
            break
        start += 100
    return items


def parse(item):
    sense = item.find("sense")
    return {
        "word": re.sub(r"[-^ ]", "", item.findtext("word", "")),
        "sup_no": item.findtext("sup_no", "0").strip() or "0",
        "origin": item.findtext("origin", "").strip(),
        "grade": item.findtext("word_grade", "").strip(),
        "definition": (sense.findtext("definition", "") if sense is not None else "").strip(),
    }


def keep(entry, have):
    word = entry["word"]
    return (HANGUL.match(word) and key(word) not in have and word not in BLOCKED_WORDS
            and entry["grade"] in GRADES and entry["sup_no"] in {"0", "1"}
            and not HANJA.search(entry["origin"]) and not BLOCKED_DEFINITION.search(entry["definition"]))


def collect():
    sys.stdout.reconfigure(line_buffering=True)
    api_key = os.environ.get("KRDICT_API_KEY", "").strip()
    if not re.fullmatch(r"[0-9A-Fa-f]{32}", api_key):
        raise SystemExit("KRDICT_API_KEY(32자리 16진수)가 필요합니다.")
    try:
        print(f"연결 확인: '나무' {len(search(api_key, '나무', 'level1', 1))}건")
    except Exception as failure:
        raise SystemExit(f"한국어기초사전 API에 연결하지 못했습니다: {failure}")
    jobs = [(q, level) for q in SYLLABLES for level in ("level1", "level2")]
    entries = []
    for n, (q, level) in enumerate(jobs, 1):
        found = pages(api_key, q, level)
        entries += [parse(i) for i in found]
        if n % 20 == 0:
            print(f"{n}/{len(jobs)} 검색 완료, 누적 {len(entries)}개")
    print(f"받은 항목 {len(entries)}개")
    have, rows = existing_words(), {}
    for e in entries:
        if not keep(e, have):
            continue
        for category, conf in CATEGORIES.items():
            if conf["hint"].search(e["definition"]):
                rows.setdefault((category, e["word"]), e)
    os.makedirs(DATA, exist_ok=True)
    path = os.path.join(DATA, "candidates.csv")
    with open(path, "w", encoding="utf-8", newline="") as f:
        w = csv.writer(f)
        w.writerow(["category", "word", "grade", "origin", "definition"])
        for (category, word), e in sorted(rows.items()):
            w.writerow([category, word, e["grade"], e["origin"], e["definition"]])
    counts = {c: sum(1 for cat, _ in rows if cat == c) for c in CATEGORIES}
    print(f"{path}: {len(rows)}개 {counts}")
    summary = os.environ.get("GITHUB_STEP_SUMMARY")
    if summary:
        with open(summary, "a", encoding="utf-8") as f:
            f.write("## 한국어기초사전 단어 후보 (초급·중급, 대표 뜻, 한자어 제외)\n\n| 카테고리 | 후보 수 | 예시 |\n| --- | ---: | --- |\n")
            for c in CATEGORIES:
                words = [wd for cat, wd in sorted(rows) if cat == c]
                f.write(f"| {c} | {len(words)} | {', '.join(words[:15])} |\n")


if __name__ == "__main__":
    {"collect": collect}.get(sys.argv[1] if len(sys.argv) > 1 else "", lambda: sys.exit(__doc__))()
