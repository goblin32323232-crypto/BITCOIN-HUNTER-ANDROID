# BITCOIN HUNTER AI — Android 0.6.1

Mobilna aplikacja Android. Bez Termuxa i bez Pythona na telefonie.

## Budowanie APK
Repozytorium zawiera workflow GitHub Actions: **Actions → Build Android APK → Run workflow**. Po zakończeniu pobierz artefakt `bitcoin-hunter-ai-debug-apk`.

## Funkcje
- mobilny pulpit Mission Control
- lokalny rejestr publicznych danych
- walidacja kluczy publicznych i adresów P2PKH
- analiza statystyczna i duplikatów
- lokalna baza SQLite
- import CSV i eksport raportów
- demonstracyjny solver na małej grupie modularnej

## Ograniczenia
Aplikacja nie odzyskuje ani nie zgaduje kluczy prywatnych Bitcoin. Analizuje jawne dane i edukacyjne przykłady. Nie komunikuje się z portfelem ani nie wykonuje transakcji.
