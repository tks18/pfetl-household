# Phase 054 - Credit Card Billing Cycle Semantics

**Expected effort:** 2-3 focused hours  
**Previous:** Phase 053  
**Next:** Phase 055  
**Risk:** High  
**Runtime behavior change:** Deterministic statement/payment periods become computable  
**Schema/persistence change:** None

## 1. Outcome

Define one deterministic `CardBillingCyclePolicy` that converts a card profile plus a calendar context into statement windows, statement closing dates and payment due dates. This phase owns date semantics only.

## 2. Why this phase exists here

Card purchases and settlements cannot be implemented safely until “which statement owns this purchase?” has one answer, including February and day-31 cards.

## 3. Inherited state

Phase 053 provides validated day-of-month policy. Household already has Clock/date abstractions and exact transaction dates from earlier phases.

## 4. Target state

For any card and transaction date, the system can deterministically answer: current statement window, closing date, due date, and the statement to which a purchase belongs. No persistence is required.

## 5. Files and symbols in scope

### Create
- `CreditCardBillingCycle.kt` value/read model
- `CardBillingCyclePolicy.kt` pure domain service
- exhaustive common tests

### Modify
- no repositories unless an existing query API needs a typed date-range value

### Do not modify
- card profile schema
- transaction rows
- settlement persistence
- UI

## 6. Detailed design

### Day-of-month normalization
A configured day 29/30/31 on a shorter month resolves to that month’s last valid calendar day. Do not roll into the next month.

### Statement window
Use an explicit half-open/closed convention and test it. Recommended canonical convention: `(previousClosingDate, currentClosingDate]`. A purchase exactly on closing date belongs to the statement closing that date; a purchase the next day belongs to the next statement.

### Due date
Resolve configured payment day in the month after the closing date unless source/product policy later proves a different rule is required. Short-month normalization applies. If due day would not be after closing under a proposed calculation, advance to the next valid month; never create negative billing intervals.

### Time zones
Billing membership is based on Household local transaction date, not UTC instant. Do not let device timezone conversion move a purchase between statements.

## 7. Implementation sequence

1. Implement pure date helpers.
2. Implement closing-date resolver.
3. Implement statement-window resolver.
4. Implement due-date resolver.
5. Add boundary matrix for every month length/leap year.
6. Add property-style tests around closing-day edges.

## 8. Required tests and proof

Required matrix includes closing days 1, 15, 28, 29, 30, 31 across leap/non-leap February, April, December/January rollover; purchase on previous close, close+1, current close; due days 1/31; timezone-independent local-date behavior.

## 9. Non-goals / do not pull forward

Do not query transactions, calculate statement totals, infer bank-specific grace periods, implement holidays/business-day shifts, or persist generated cycles.

## 10. Completion checklist

- [ ] Short-month policy is explicit and tested.
- [ ] Statement boundary inclusion is explicit and tested.
- [ ] Year rollover is deterministic.
- [ ] Due date is always after statement close.
- [ ] Pure domain tests cover leap years and 31-day policies.
- [ ] No persistence/UI work leaked in.

## 11. Handoff to Phase 055

Phase 055 may assume every card transaction date can be mapped deterministically to a statement cycle.
