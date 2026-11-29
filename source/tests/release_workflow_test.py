#!/usr/bin/env python3
"""Guard release gates, unique jobs and shell syntax."""
from pathlib import Path
import re
import subprocess
import textwrap

root = Path(__file__).resolve().parents[2]
workflow = (root / ".github/workflows/release-bundle.yml").read_text()
header, jobs = workflow.split("\njobs:\n", 1)
assert re.findall(r"^  ([\w-]+):$", jobs, re.M) == ["package", "publish"]
assert "  push:\n    branches: [rc11-final]" in header and "  workflow_dispatch:" in header
assert "default: false" in header
release_gate = "github.event_name == 'push' && github.ref == 'refs/heads/rc11-final' && github.event.head_commit.message == 'Release 1.0.0-rc.11'"
assert jobs.count(release_gate) == 2
assert "if: github.event_name == 'workflow_dispatch' || (" + release_gate + ")" in jobs
assert "if: (github.event_name == 'workflow_dispatch' && inputs.publish == true) || (" + release_gate + ")" in jobs
assert "    needs: package" in jobs
assert '--prerelease' in jobs and '--draft' not in jobs
assert 'test "$VERSION" = "1.0.0-rc.11"' in jobs
lines = workflow.splitlines()
blocks = 0
for i, line in enumerate(lines):
    if not line.strip().startswith("run: |"):
        continue
    indent = len(line) - len(line.lstrip())
    end = i + 1
    while end < len(lines) and (not lines[end].strip() or len(lines[end]) - len(lines[end].lstrip()) > indent):
        end += 1
    body = textwrap.dedent("\n".join(lines[i+1:end])) + "\n"
    subprocess.run(["bash", "-n"], input=body, text=True, check=True)
    blocks += 1
assert blocks >= 4
print("Release workflow structure and", blocks, "shell blocks passed")

# RC12 must use the permanent signing identity and publish only after verified packaging.
candidate = (root / ".github/workflows/rc12-candidate.yml").read_text()
script = (root / "source/tools/build-rc12-candidate.sh").read_text()
assert "branches: [rc12-final]" in candidate and "default: false" in candidate
assert "needs: package" in candidate and "--latest" in candidate
assert "--prerelease" not in candidate and "--draft" not in candidate
assert "secrets.MOD_KEY" in candidate and "secrets.MOD_KEY_PUB" in candidate
assert 'build-rc12-candidate.sh owner "$KEY"' in candidate
assert "keygen" not in candidate and "keygen" not in script
assert 'test "$MODE" = owner' in script
assert "1.0.0-rc.12" in script and "phone-projection-scaling-1.0.0.zip" in script
assert "pps-ci-test-source" not in script
subprocess.run(["bash", "-n"], input=script, text=True, check=True)
lines=candidate.splitlines()
for i,line in enumerate(lines):
    if line.strip()!="run: |": continue
    indent=len(line)-len(line.lstrip())
    end=i+1
    while end<len(lines) and (not lines[end].strip() or len(lines[end])-len(lines[end].lstrip())>indent): end+=1
    subprocess.run(["bash","-n"],input=textwrap.dedent("\n".join(lines[i+1:end]))+"\n",text=True,check=True)
print("RC12 owner-signing gates and shell syntax passed")
