# Phase 061 - Credit Card Subsystem Certification

**Expected effort:** 2-3 focused hours  
**Previous:** Phase 060  
**Next:** Phase 062  
**Risk:** Critical certification gate  
**Runtime behavior change:** None beyond fixes required to pass  
**Schema/persistence change:** None unless a proven defect requires amendment

## 1. Outcome

Certify the ordinary credit-card subsystem end-to-end before debit cards/installments extend it. This phase is a proof gate, not a feature grab-bag.

## 2. Why this phase exists here

Card behavior crosses account classification, transaction persistence, billing dates, analytics recognition, settlement and background execution. A dedicated gate prevents hidden double counting from propagating into installments and later analytics.

## 3. Inherited state

Phases 053-060 are complete. Ordinary transaction entry is already certified through Phase 052.

## 4. Target state

A synthetic multi-cycle card history reconciles exactly under both recognition modes; manual and automatic settlement use one write path; UI remains fast/accessibile; no duplicate accounting state exists.

## 5. Files and symbols in scope

### Create/modify
- focused certification fixtures/tests/benchmarks only
- fix defects in owning files discovered by certification

### Explicitly do not create
- installments
- debit-card behavior
- rewards/interest/minimum-due engine
- new card architecture to make tests pass

## 6. Detailed design

### Financial certification matrix
Build at least two cards and one payment account. Cover purchases before/on/after close, rebate, month-end 31 policy, leap February, manual settlement, auto-pay retry, policy switch, edit/delete purchase before settlement, and attempted duplicate settlement.

Prove separately:
1. card outstanding liability;
2. payment-account cash movement;
3. statement amount due;
4. recognized expense under TRANSACTION_TIME;
5. recognized expense under LUMP_SUM_AT_SETTLEMENT.

No unexplained delta is allowed.

### Product certification
On physical Android: create card profile, post expense using normal editor, inspect statement, pay manually, enable auto-pay on another card, verify visual states. Run dark/light, 200% font, TalkBack on critical amount/action, predictive back, and duplicate-tap tests.

### Performance
Statement query and account opening must remain responsive on synthetic multi-year history. Measure before optimizing; do not introduce caches without evidence.

## 7. Implementation sequence

1. Build deterministic certification fixture.
2. Run pure/domain and DB reconciliation.
3. Run both recognition modes on identical ledger.
4. Run settlement/auto-pay idempotence matrix.
5. Execute Android usability/accessibility/golden checks.
6. Run `verifyFast` and relevant full/visual/performance gates.
7. Fix only owning defects; rerun from clean state.

## 8. Required tests and proof

Exit assertions include: purchases never double count at settlement; card/payment balances return exact expected values; statement boundary matrix green; auto-pay retry safe; policy switch causes zero ledger mutation; ordinary bank/cash expense flows unchanged; fresh DB and migrated DB both pass.

## 9. Non-goals / do not pull forward

Do not add installments, statement import, interest, rewards, credit score, minimum-payment strategy, or new analytics dashboards.

## 10. Completion checklist

- [ ] Zero unexplained financial delta across certification fixture.
- [ ] Both recognition modes proven on same ledger.
- [ ] Manual and auto settlement share one canonical service.
- [ ] Duplicate settlement impossible.
- [ ] Month-end/leap-year billing tests pass.
- [ ] Physical-device UX/accessibility gate passes.
- [ ] Performance is measured and acceptable.
- [ ] Full inherited regression suite is green.

## 11. Handoff to Phase 062

Phase 062 may extend the stable account/card kernel with debit-card linked-account semantics or installments according to the roadmap. It may rely on ordinary credit-card purchase, statement, recognition and settlement behavior as certified truth.
