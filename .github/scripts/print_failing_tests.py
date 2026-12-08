import glob, re

shown = 0
for f in glob.glob("**/build/test-results/test/*.xml", recursive=True):
    try:
        data = open(f, encoding="utf-8").read()
    except OSError:
        continue
    for m in re.finditer(
        r'<testcase[^>]*?\sname="([^"]+)"[^>]*>\s*<(?:failure|error)[^>]*message="([^"]{0,300})',
        data,
    ):
        msg = m.group(2)[:200].replace("\n", " ").replace("<", "[").replace(">", "]")
        print("::error title=Failing test::" + m.group(1) + " x " + msg)
        shown += 1
        if shown >= 8:
            break
    if shown >= 8:
        break
