# Ожидаемый вывод для samples/partial/

Запуск: `java ... by.strimka.Main samples\partial\one-team-broken.csv`.

## one-team-broken.csv
Команда «Payments» оценена, команда «Broken» исключена из-за ошибки в строке 3.
Код возврата 2, отчёт создаётся только для «Payments».
```
строка 3, колонка «testingTime»: используйте точку, получено «200,5»
Найдено ошибок: 1. Отчёт неполный: не оценены команды «Broken».
```
