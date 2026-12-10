#!/usr/bin/env python3
"""Compares a JUnit XML report directory with the list of known failures.

Usage: check-test-results.py RESULTS_DIR KNOWN_FAILURES [MIN_TESTS]

Writes a Markdown summary to $GITHUB_STEP_SUMMARY (or stdout) and exits 1 when a
test fails that is not a known failure, or when fewer than MIN_TESTS tests ran
(the suite was cut short, e.g. killed for memory).
"""
import glob, os, sys, xml.etree.ElementTree as ET

results_dir, known_file = sys.argv[1], sys.argv[2]
min_tests = int(sys.argv[3]) if len(sys.argv) > 3 else 1

known = set()
with open(known_file) as f:
    for line in f:
        line = line.strip()
        if line and not line.startswith('#'):
            cls, name = (s.strip() for s in line.split('|', 1))
            known.add((cls, name))

status = {}
for path in glob.glob(os.path.join(results_dir, '*.xml')):
    for tc in ET.parse(path).getroot().iter('testcase'):
        key = (tc.get('classname', '').split('.')[-1], tc.get('name', ''))
        if tc.find('failure') is not None or tc.find('error') is not None:
            el = tc.find('failure') if tc.find('failure') is not None else tc.find('error')
            status[key] = ('fail', (el.get('message') or '').strip().splitlines()[:1])
        elif tc.find('skipped') is not None:
            status[key] = ('skip', [])
        else:
            status[key] = ('pass', [])

count = lambda s: sum(1 for v in status.values() if v[0] == s)
new = sorted(k for k, v in status.items() if v[0] == 'fail' and k not in known)
still = sorted(k for k, v in status.items() if v[0] == 'fail' and k in known)
fixed = sorted(k for k, v in status.items() if v[0] == 'pass' and k in known)
missing = sorted(k for k in known if k not in status)

out = []
ok = not new and len(status) >= min_tests
out.append(f"## Doop test suite: {'OK' if ok else 'FAILED'}\n")
out.append(f"{len(status)} tests: {count('pass')} passed, {count('fail')} failed "
           f"({len(still)} known, {len(new)} new), {count('skip')} skipped.\n")
if len(status) < min_tests:
    out.append(f"**Only {len(status)} tests ran (expected at least {min_tests}): the suite was cut short.**\n")
def table(title, keys, with_msg=False):
    if not keys: return
    out.append(f"### {title}\n")
    for cls, name in keys:
        msg = status.get((cls, name), (None, []))[1]
        out.append(f"- `{cls}` {name}" + (f": {msg[0][:200]}" if with_msg and msg else ""))
    out.append("")
table("New failures", new, True)
table("Known failures that now pass (remove from src/test/known-failures.txt)", fixed)
table("Known failures that did not run", missing)
table("Known failures (docs/known-test-failures.md)", still)

text = "\n".join(out) + "\n"
summary = os.environ.get('GITHUB_STEP_SUMMARY')
if summary:
    with open(summary, 'a') as f: f.write(text)
print(text)
sys.exit(0 if ok else 1)
