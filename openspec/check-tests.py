#!/usr/bin/env python3
"""Checks that the specs and the tests agree.

1. Every test named in a spec ("Class.method") exists in the test sources.
2. Every @Test in the project is named by at least one spec scenario.
3. Every scenario either names a test or says "Check: on device".

Run from the project root: python3 openspec/check-tests.py
"""
import pathlib, re, sys

root = pathlib.Path(__file__).resolve().parent.parent
tests = {}
for f in list(root.glob("engine/src/test/**/*.kt")) + list(root.glob("app/src/test/**/*.kt")):
    src = f.read_text()
    cls = re.search(r"^class (\w+)", src, re.M)
    if not cls:
        continue
    for m in re.finditer(r"@Test(?:\([^)]*\))?\s*(?:\n\s*)?fun (\w+)", src):
        tests[f"{cls.group(1)}.{m.group(1)}"] = f.relative_to(root)

named, problems = set(), []
for spec in sorted(root.glob("openspec/specs/*/spec.md")):
    text = spec.read_text()
    for scenario in re.split(r"^#### Scenario: ", text, flags=re.M)[1:]:
        title = scenario.splitlines()[0]
        refs = re.findall(r"`(\w+\.\w+)`", scenario)
        if not refs and "Check:" not in scenario:
            problems.append(f"{spec.parent.name}: scenario '{title}' names no test")
        for r in refs:
            named.add(r)
            if r not in tests:
                problems.append(f"{spec.parent.name}: scenario '{title}' names missing test {r}")

for t in sorted(set(tests) - named):
    problems.append(f"test {t} ({tests[t]}) is not named in any spec")

print(f"{len(tests)} tests, {len(named & set(tests))} named in specs")
if problems:
    print("\n".join(problems))
    sys.exit(1)
print("Specs and tests agree.")
