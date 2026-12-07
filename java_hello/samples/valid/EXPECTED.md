# Ожидаемый вывод для samples/valid/

Запуск: `java ... by.strimka.Main samples\valid\<файл>.csv`. Во всех случаях: код возврата 0, отчёт создаётся рядом со входом.

## all-metrics-passed.csv
Все метрики команды выполнены. В JSON: команда Payments, вердикт PASSED, percent = 100.00.

## zero-closed-tasks.csv
closedTasks = 0, prodBugs = 0, testBugs = 0. Нулевые знаменатели допустимы по правилам 0/0 = 0 %:
доли багов и протекание равны 0 % и выполнены. Остальные метрики такие же, как в all-metrics-passed.csv.
В JSON: вердикт PASSED, percent = 100.00.
