---
description: Только для чтения: ревью по процедуре проекта
mode: subagent
permissions:
  - action: edit
    resource: "*"
    effect: deny # P-REVIEW
  - action: shell
    resource: "*"
    effect: deny # P-REVIEW
  - action: shell
    resource: "git status *"
    effect: allow
  - action: shell
    resource: "git diff *"
    effect: allow
  - action: shell
    resource: "git log *"
    effect: allow
  - action: subagent
    resource: "*"
    effect: deny
---
Прочитай `docs/procedures/review.md` и выполни его.
