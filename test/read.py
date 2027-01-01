"""Reads what the stand-in got."""
import json
import sys

rows = [json.loads(line) for line in open("sent.jsonl")]
print(rows[0]["goal"])
print(rows[1]["goal"])
words = ["What", "The", "SHAKY", "ENDS", "EMPTY", "LOST", "NOTABLE"]
checks = {
    "the questions are those asked": [row["goal"].split()[0] for row in rows[:7]] == words,
    "the question came whole": rows[0]["goal"].startswith('What is "new" in K\u00f6ln?\n\\ now\n\nAnswer in'),
    "the columns came": '["river","length in km"]' in rows[1]["goal"].replace('", "', '","'),
    "the key and the address": all(row["key"] == "Bearer test-key" and row["path"] == "/api/v1/agent" for row in rows),
    "every question has a number of its own": len({row["idempotencyKey"] for row in rows}) == len(rows),
}
for name, good in checks.items():
    print("ok   " if good else "FAIL ", name)
sys.exit(not all(checks.values()))
