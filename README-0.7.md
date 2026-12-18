# Bitcoin Hunter AI 0.7.0

Android research companion for the Bitcoin Puzzle 1–160 catalogue.

## What it does

- Downloads the public 160-record catalogue from lotterypuzzle.org.
- Verifies the exact SHA-256 digest before importing any data.
- Checks all IDs, Bitcoin P2PKH address formats, puzzle bit lengths, hexadecimal range boundaries, decimal range sizes, and target classes.
- Stores the verified catalogue locally in SQLite.
- Provides search, status filters, exact range details, and JSON export.
- Includes unit tests for range mathematics and target classification.

## What it does not do

This release is a catalogue, validation, and research application. It does not brute-force private keys, run a Pollard Kangaroo search, connect to wallets, or sign/spend transactions. A P2PKH address exposes HASH160, not the public key; interval ECDLP methods cannot be applied to HASH160 alone.

## Install

Download the **bitcoin-hunter-ai-0.7.0-debug-apk** artifact from the successful GitHub Actions run for branch `nexus-catalog-0.7`, unzip it, and install `app-debug.apk` on Android 8.0 or newer. The first catalogue update needs an internet connection. After syncing, the catalogue remains available offline.

## Data source

lotterypuzzle.org, catalogue snapshot 2026-12-13, 160 records, CC BY 4.0.
SHA-256 of `puzzles.json`:
`a58281a32d71d6412d87b915877d85cc782027dd77139b27f3c2fff5205a9529`

Catalogue values labelled reward are nominal allocations, not live balances. Status values are from the dated snapshot, not a live chain scan.
