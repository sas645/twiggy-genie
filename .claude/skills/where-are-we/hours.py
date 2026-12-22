"""Hours left until the deadline and hours of work not ticked yet. Used by /where-are-we and /progress-check."""
import re
from datetime import datetime
from pathlib import Path

deadline = datetime.fromisoformat("2026-12-26T16:00:00+05:30")
left = (deadline - datetime.now().astimezone()).total_seconds() / 3600
print(f"{left:.1f} hours until Sat 26 Dec, 16:00 IST")

day, total, count = "", 0.0, 0
for line in Path("docs/TASKS.md").read_text(encoding="utf-8").splitlines():
    if line.startswith("## "):
        day = line[3:].split(":")[0]
    task = re.match(r"- \[ \] \*\*(T\d+).*?\(([\d.]+) h\)", line)
    if task:
        total += float(task[2])
        count += 1
        print(f"  {day}  {task[1]}  {task[2]:>4} h   running total {total:g} h")
print(f"{total:g} hours of work in {count} unticked tasks")
