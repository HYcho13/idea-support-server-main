#!/usr/bin/env python3
"""Write a Markdown table of Gradle JUnit results to the GitHub Actions job summary.

Usage: python3 scripts/test-summary.py [results-dir]  (default build/test-results)
Groups tests by size (small/medium/large package) and lists every failure.
"""
import glob
import os
import sys
import xml.etree.ElementTree as ET

root = sys.argv[1] if len(sys.argv) > 1 else "build/test-results"
rows, failures = {}, []
for path in sorted(glob.glob(os.path.join(root, "**", "TEST-*.xml"), recursive=True)):
    suite = ET.parse(path).getroot()
    name = suite.get("name", "")
    parts = name.split(".")
    size = next((p for p in parts if p in ("small", "medium", "large")), "기타")
    row = rows.setdefault(size, {"total": 0, "failed": 0, "skipped": 0, "time": 0.0})
    for case in suite.iter("testcase"):
        row["total"] += 1
        row["time"] += float(case.get("time") or 0)
        if case.find("skipped") is not None:
            row["skipped"] += 1
        problem = case.find("failure")
        if problem is None:
            problem = case.find("error")
        if problem is not None:
            row["failed"] += 1
            message = (problem.get("message") or "").strip().splitlines()
            failures.append(f"`{name.split('.')[-1]}` › {case.get('name')}: {message[0][:200] if message else ''}")

order = [s for s in ("small", "medium", "large", "기타") if s in rows]
total = {k: sum(rows[s][k] for s in order) for k in ("total", "failed", "skipped", "time")}
lines = ["## 테스트 결과", ""]
if not order:
    lines.append("테스트 결과 파일이 없습니다 (빌드 또는 lint 단계에서 멈췄을 수 있음).")
else:
    status = "✅ 전체 통과" if total["failed"] == 0 else f"❌ {total['failed']}개 실패"
    lines += [f"**{status}** · 전체 {total['total']}개 · 건너뜀 {total['skipped']}개", "",
              "| 크기 | 전체 | 통과 | 실패 | 건너뜀 | 시간(초) |", "| --- | ---: | ---: | ---: | ---: | ---: |"]
    for s in order + ["합계"]:
        r = total if s == "합계" else rows[s]
        passed = r["total"] - r["failed"] - r["skipped"]
        label = f"**{s}**" if s == "합계" else s
        lines.append(f"| {label} | {r['total']} | {passed} | {r['failed']} | {r['skipped']} | {r['time']:.1f} |")
    if failures:
        lines += ["", "### 실패한 테스트", ""] + [f"- {f}" for f in failures[:50]]
text = "\n".join(lines) + "\n"
target = os.environ.get("GITHUB_STEP_SUMMARY")
if target:
    with open(target, "a", encoding="utf-8") as out:
        out.write(text)
print(text)
