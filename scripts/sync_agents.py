"""서비스 저장소 AGENTS.md의 공통 규칙 부분을 docs/개발_공통_규칙.md와 같게 맞춘다.

AGENTS.md에서 아래 두 표시 줄 사이만 바꾸고, 그 밖(「이 서비스」 절 등)은 건드리지 않는다.

    <!-- 공통 규칙 시작 ... -->
    <!-- 공통 규칙 끝 -->

쓰는 법 (Python 3.9 이상, 설치할 것 없음)

    py scripts/sync_agents.py ../contract-service ../document-service      # 바꾼다
    py scripts/sync_agents.py --check ../contract-service                  # 다르면 종료 코드 1

복사하는 내용은 원본의 "## 1." 줄부터 끝까지다. 바꾼 뒤에는 저장소마다 커밋하고 PR을 올린다.
"""
import pathlib
import sys

RULES = pathlib.Path(__file__).resolve().parent.parent / "docs" / "개발_공통_규칙.md"
BEGIN = "<!-- 공통 규칙 시작: cnsFinalProject/common 저장소 docs/개발_공통_규칙.md의 복사본이다. 여기서 고치지 않는다 -->"
END = "<!-- 공통 규칙 끝 -->"
BEGIN_PREFIX = "<!-- 공통 규칙 시작"


def rules_body() -> str:
    text = RULES.read_text(encoding="utf-8")
    start = text.find("\n## 1.")
    if start < 0:
        raise SystemExit(f"{RULES}에 '## 1.' 줄이 없다")
    return text[start + 1:].rstrip() + "\n"


def synced(agents: str, body: str) -> str:
    begin = agents.find(BEGIN_PREFIX)
    end = agents.find(END)
    if begin < 0 or end < 0 or end < begin:
        raise ValueError("공통 규칙 표시 줄이 없거나 순서가 틀렸다")
    return agents[:begin] + BEGIN + "\n" + body + agents[end:]


def main(argv) -> int:
    check = "--check" in argv
    repos = [a for a in argv if a != "--check"]
    if not repos:
        print(__doc__)
        return 2
    body = rules_body()
    differs = False
    failed = False
    for repo in repos:
        path = pathlib.Path(repo) / "AGENTS.md"
        try:
            old = path.read_text(encoding="utf-8")
            new = synced(old, body)
        except (OSError, ValueError) as e:
            print(f"{path}: {e}")
            failed = True
            continue
        if old.replace("\r\n", "\n") == new.replace("\r\n", "\n"):
            print(f"{path}: 같음")
            continue
        differs = True
        if check:
            print(f"{path}: 원본과 다름")
        else:
            with open(path, "w", encoding="utf-8", newline="\n") as f:
                f.write(new.replace("\r\n", "\n"))
            print(f"{path}: 바꿈")
    return 1 if failed or (differs and check) else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
