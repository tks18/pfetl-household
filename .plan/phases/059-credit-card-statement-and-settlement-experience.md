# Phase 059 - Credit Card Statement and Settlement Experience

**Expected effort:** 2-3 focused hours  
**Previous:** Phase 058  
**Next:** Phase 060  
**Risk:** Medium  
**Runtime behavior change:** Users can inspect and settle a card statement on Android  
**Schema/persistence change:** None

## 1. Outcome

Create the first dedicated card statement surface and settlement flow using the Phase 057/058 services. The UX must make “purchases”, “amount due”, “due date”, “payment account” and “pay” visually unambiguous.

## 2. Why this phase exists here

The card domain is now safe enough to expose. Money Manager surfaces card behavior through accounts; Household should preserve discoverability but provide a more modern, focused statement/payment experience.

## 3. Inherited state

Account workspaces and Material components exist. Statement computation and settlement service are authoritative. The transaction editor remains the purchase-entry surface.

## 4. Target state

From a credit-card account, the user can open current statement details, inspect cycle and transactions, choose/confirm payment account, and settle. Success immediately refreshes card/payment balances and statement status.

## 5. Files and symbols in scope

### Create
- Android card statement route/screen/ViewModel
- settlement confirmation sheet/dialog
- previews/goldens for unpaid/paid/empty/error states

### Modify
- Account/card entry point only enough to navigate to statement
- composition root

### Do not modify
- transaction editor financial services
- settlement SQL
- analytics screens

## 6. Detailed design

### Screen hierarchy
Top: card identity + current outstanding. Statement card: cycle dates, due date, amount due, status. Activity list: purchases/rebates in statement. Primary action: `Pay statement` only when payable.

### Settlement flow
Tap Pay -> bottom sheet shows amount, source payment account, resulting source balance if cheaply available, due date, and explicit confirmation. The UI sends one settlement command. Disable duplicate taps while saving.

### Motion/haptics
Use expressive motion for opening statement/confirmation and a single success haptic after committed payment. No celebratory animation that obscures balances.

### Accessibility
TalkBack must announce card, due amount/date, payment account and payment status as meaningful groups. Monetary color is never the sole signal.

## 7. Implementation sequence

1. Add route/ViewModel using read services.
2. Build statement summary and activity list.
3. Build payment-account selection/confirmation.
4. Wire settlement command with loading/error/success state.
5. Add previews/goldens.
6. Physical-device test with keyboard not required except account search selector.

## 8. Required tests and proof

UI tests: unpaid -> pay -> paid; duplicate tap blocked; settlement failure leaves screen unpaid and retryable; archived/unavailable payment account handled; long card/account names; dark/light; 200% font; TalkBack labels; predictive back from confirmation returns without writing.

## 9. Non-goals / do not pull forward

Do not add card purchase editor, installments, auto-pay execution, rewards, statement PDFs or card analytics.

## 10. Completion checklist

- [ ] Card statement is reachable from account context.
- [ ] Payment action delegates to settlement service only.
- [ ] Success/error states are honest.
- [ ] Duplicate payment taps cannot double settle.
- [ ] Golden/accessibility states pass.
- [ ] Existing transaction entry remains unchanged.

## 11. Handoff to Phase 060

Phase 060 may automate the already-proven settlement service; it must not invent a second payment path.
