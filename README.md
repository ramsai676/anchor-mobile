# Anchor

Android app that reads a contract and tells you what is in it, with every
finding pointing at the clause it came from.

Built for the RevenueCat Shipaton 2026 Next Gen Award.

## Why

Summarising tools give you a confident paragraph about your contract and no way
to check it. If the summary is wrong you have no idea, because nothing connects
it back to the document. So this one does not summarise. It finds terms and
shows you where they are.

## The rule the whole thing follows

A rule can only point at text that is already in the document. There is no code
path that writes a new sentence about your contract, so there is nothing that
could make one up.

There is a test for it:

    every matched span exists verbatim in the source document

If that fails the app has invented something and the build is broken. Run the
tests before changing any rule.

## What it does

1. Splits the document into numbered clauses.
2. Runs 25 patterns over each clause, looking for the terms that decide what a
   contract costs and how you get out of it: auto-renewal, uncapped liability,
   unilateral price rises, non-competes, indemnities.
3. Checks whether one-sided rights are actually one-sided, by counting which
   party holds each right.
4. Shows each finding with the clause number, the quote, and a tap that opens
   the clause with the matching words highlighted.

On the bundled sample agreement: 28 findings over 39 clauses, 6 of them risks.

Nothing is uploaded. There is no server. It works offline.

## Money

Three documents a month free, then Pro.

RevenueCat handles the subscription. The app does not track whether you paid, it
reads the `pro` entitlement off `CustomerInfo`, so clearing app data or
reinstalling does not reset anything that matters. The paywall gets its prices
from the current offering instead of hardcoding them.

## Running it

    ./gradlew test
    ./gradlew assembleDebug

You need `sdk.dir` in `local.properties`. Purchases stay switched off unless you
also add your own key:

    revenuecat.apiKey=goog_xxxxxxxxxxxxxxxxxxxx

No key is fine. The app still builds and still reads contracts, the paywall just
says purchasing is off. I did not want a clone of this to be useless without my
account.

## Known limitations

- Scanned PDFs do not work. No OCR, so a photo of a contract gets rejected.
- English only. The patterns are written against English contract drafting.
- The patterns are good at common commercial terms and will miss anything
  unusually drafted. It is a reading aid, not a lawyer.
- Long documents are analysed on a background thread but the whole text sits in
  memory.

## Stack

Kotlin, Compose, Material 3, RevenueCat, PDFBox for Android, DataStore.
minSdk 26.

## Tests

`app/src/test`. The assertions check specific clause numbers rather than
counting findings, because an earlier version of the clause splitter merged 7.2
into 7.1 and every citation after it pointed at the wrong place while the counts
still looked fine.

## Licence

MIT.
