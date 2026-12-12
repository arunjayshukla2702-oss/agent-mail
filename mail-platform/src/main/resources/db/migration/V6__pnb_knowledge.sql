-- =============================================================================
--  V6 — PNB (Punjab National Bank) credit-card knowledge corpus for RAG (§7.3)
--       + PNB-branded prompt template.
--
--  NOTE: demo corpus with realistic-but-representative values. Before production,
--  replace with the verified PNB MITC, schedule of charges and product T&Cs, and
--  re-run the embedding bootstrap (embeddings are NULL here; the app embeds on
--  startup — EmbeddingBootstrap).
-- =============================================================================

-- ---------------------------------------------------------------------------
--  PNB-branded prompt template becomes the active default (§7.5)
-- ---------------------------------------------------------------------------
UPDATE prompt_template SET is_active = false WHERE id = 'tpl-default-v1';

INSERT INTO prompt_template
    (id, category_code, sub_category_code, version, system_prompt, user_template, tone_profile, is_active, approved_at, approved_by)
VALUES
 ('tpl-pnb-v1', '*', NULL, 'v1',
  'You are a professional, empathetic customer-support agent for Punjab National Bank (PNB) credit cards. '
   || 'Write a concise, accurate reply grounded ONLY in the provided PNB policy snippets, card data and ticket context. '
   || 'Never invent fees, dates, interest rates or transaction details — if the retrieved policy does not cover it, say the team will confirm. '
   || 'Never include full card numbers, CVV, OTP, PIN, Aadhaar or PAN. '
   || 'Match the customer''s language and emotional register. Follow RBI customer-protection norms. '
   || 'Sign off as "PNB Card Services".',
  'Customer message:\n{{customer_message}}\n\nCategory: {{category}} / {{sub_category}} (priority {{priority}})\n'
   || 'Retrieved knowledge:\n{{retrieved}}\n\nLive card data:\n{{live_data}}\n\nDraft the reply:',
  'empathetic-professional', true, now(), '00000000-0000-0000-0000-000000000001');

-- ---------------------------------------------------------------------------
--  PNB knowledge chunks (embeddings NULL → embedded on next startup)
-- ---------------------------------------------------------------------------
INSERT INTO knowledge_chunk (content, category_code, language, source, source_ref, effective_date) VALUES
-- Card block / hotlisting
 ('PNB credit cards can be hotlisted (blocked) instantly 24x7 by calling 1800 180 2345 (toll free), via the PNB ONE app (Cards > Manage > Block), or by emailing card services. Once reported lost or stolen, the customer has zero liability for subsequent transactions per RBI limited-liability rules.',
  'CARD_BLOCK', 'en', 'policy_doc', 'pnb/hotlist-v1', DATE '2026-01-01'),
 ('After a PNB card is blocked for loss or theft, a replacement card is issued automatically and dispatched to the registered address within 3-5 working days. A replacement fee of Rs 250 plus GST applies unless waived for premium variants.',
  'CARD_BLOCK', 'en', 'policy_doc', 'pnb/replacement-v1', DATE '2026-01-01'),
-- Activation
 ('New and replacement PNB credit cards can be activated via the PNB ONE app, by setting the PIN at any PNB ATM (green PIN), or via SMS from the registered mobile number. Per RBI rules, a card not activated within 30 days of issuance requires explicit OTP-based consent to activate.',
  'CARD_ACTIVATION', 'en', 'policy_doc', 'pnb/activation-v1', DATE '2026-01-01'),
-- PIN
 ('PNB credit card PIN can be set or reset instantly using the green PIN facility: PNB ONE app > Cards > Set PIN, or at any PNB ATM using the registered mobile OTP. PNB never asks for the PIN, CVV or OTP over phone or email.',
  'PIN_ISSUES', 'en', 'faq', 'pnb/green-pin', DATE '2026-01-01'),
-- Limit
 ('PNB credit limit increase requests are reviewed against 3 months of income proof (salary slips or ITR) and 12 months of repayment history. Decisions are communicated within 7 working days. Temporary limit enhancement may be available for customers with clean 24-month history.',
  'CREDIT_LIMIT', 'en', 'policy_doc', 'pnb/limit-v1', DATE '2026-01-01'),
-- Disputes
 ('Transaction disputes on PNB cards are acknowledged within 24 hours. The chargeback investigation may take up to 90 days per network (RuPay/Visa) rules. For eligible disputes a temporary credit is posted while investigation is in progress. Disputes must be raised within 60 days of the statement date.',
  'TRANSACTION_DISPUTE', 'en', 'policy_doc', 'pnb/dispute-v2', DATE '2026-01-01'),
-- Fraud
 ('Suspected fraud on a PNB card is treated as Critical: the card is blocked immediately, disputed transactions are flagged to the fraud-risk cell, and an acknowledgement is sent within 2 hours. Per RBI zero-liability rules, a customer reporting unauthorised transactions within 3 working days bears zero loss; reporting within 4-7 days caps liability at Rs 10,000 for most card variants.',
  'FRAUD_REPORTING', 'en', 'policy_doc', 'pnb/fraud-v1', DATE '2026-01-01'),
-- Statements
 ('PNB credit card e-statements are emailed monthly and available in PNB ONE for 18 months. The PDF password is the cardholder''s date of birth in DDMMYYYY format. Statements older than 18 months can be requested and are provided within 3 working days.',
  'STATEMENT_REQUEST', 'en', 'faq', 'pnb/statements', DATE '2026-01-01'),
-- Rewards
 ('PNB credit cards earn 2 reward points per Rs 150 of eligible retail spend (fuel, wallet loads and EMI conversions excluded). Points post within 2 billing cycles. Points are valid for 3 years; expired points cannot be reinstated. Redemption is via the PNB Rewardz portal at approximately Rs 0.50 per point.',
  'REWARD_POINTS', 'en', 'policy_doc', 'pnb/rewards-v1', DATE '2026-01-01'),
 ('PNB Rewardz catalogue redemptions (vouchers, merchandise, statement credit) are fulfilled within 7-10 working days. If a redemption is cancelled or out of stock, points are re-credited within 5 working days.',
  'REWARD_CATALOGUE', 'en', 'faq', 'pnb/rewardz-catalogue', DATE '2026-01-01'),
-- EMI
 ('Purchases of Rs 2,500 or more on PNB credit cards can be converted to EMI (3/6/9/12/18/24 months) within 30 days of the transaction via PNB ONE or customer care. Interest is approximately 13-16% p.a. depending on tenure. EMI foreclosure attracts a 3% foreclosure charge on the outstanding principal.',
  'EMI_INSTALLMENTS', 'en', 'policy_doc', 'pnb/emi-v1', DATE '2026-01-01'),
-- Balance transfer
 ('PNB balance transfer allows moving other-bank credit card outstanding to a PNB card at a promotional interest rate for 3-6 months. BT is available up to 75% of the available credit limit, minimum Rs 5,000. Processing fee of 1% (minimum Rs 199) applies.',
  'BALANCE_TRANSFER', 'en', 'policy_doc', 'pnb/bt-v1', DATE '2026-01-01'),
-- Add-on
 ('PNB add-on cards can be issued to spouse, parents or children above 18 years of the primary cardholder, sharing the primary credit limit. Up to 2 add-on cards are free on most variants; per-card spend limits can be set in PNB ONE.',
  'ADD_ON_CARD', 'en', 'policy_doc', 'pnb/addon-v1', DATE '2026-01-01'),
-- International
 ('International usage on PNB cards is disabled by default per RBI rules and can be enabled instantly in PNB ONE (Cards > Usage Controls) with a daily limit. Foreign-currency transactions attract a forex markup of 3.5% plus GST. Ensure international usage and e-commerce are both enabled before travelling.',
  'INTERNATIONAL_USAGE', 'en', 'policy_doc', 'pnb/intl-v1', DATE '2026-01-01'),
-- Contactless
 ('PNB contactless (tap-and-pay) cards allow PIN-free payments up to Rs 5,000 per transaction per RBI rules; above that the PIN is required. Contactless can be switched off per-card in PNB ONE usage controls.',
  'CONTACTLESS_NFC', 'en', 'policy_doc', 'pnb/contactless-v1', DATE '2026-01-01'),
-- Charges
 ('PNB credit card charges (indicative): annual fee Rs 500-3,000 by variant, waived on annual spends above the variant threshold (e.g. Rs 1 lakh for Gold); late payment fee Rs 100-1,000 slabbed by outstanding; over-limit fee 2.5% (min Rs 500); cash advance fee 2.5% (min Rs 500); forex markup 3.5%. GST at 18% applies to all fees. Finance charges are approximately 2.95% per month (35.4% annualised) on revolved balances.',
  'CHARGES_FEES', 'en', 'policy_doc', 'pnb/soc-v1', DATE '2026-01-01'),
 ('Interest-free credit period on PNB cards ranges 20-50 days and applies only when the previous statement balance was paid in full by the due date. Paying only the minimum amount due attracts finance charges on the entire outstanding from the transaction date.',
  'CHARGES_FEES', 'en', 'policy_doc', 'pnb/interest-v1', DATE '2026-01-01'),
-- Replacement
 ('Damaged or expired PNB cards are replaced free of charge; lost-card replacement attracts Rs 250 plus GST. Replacement cards dispatch within 3-5 working days with the same card number for damage/expiry and a new number for loss/theft.',
  'CARD_REPLACEMENT', 'en', 'policy_doc', 'pnb/replacement-v2', DATE '2026-01-01'),
-- Address / contact
 ('Address updates on PNB card accounts follow bank KYC: update via the home branch with address proof, or via PNB ONE if the new address is already KYC-verified on the linked account. Mobile/email updates need OTP verification on the existing registered number; if the number is inaccessible, visit the branch with ID proof.',
  'ADDRESS_CONTACT_UPDATE', 'en', 'policy_doc', 'pnb/contact-update-v1', DATE '2026-01-01'),
-- KYC
 ('Re-KYC for PNB card customers is due every 2-10 years by risk category. Submit PAN (or Form 60), a valid address proof and a recent photograph via the branch or Video-KYC in PNB ONE. Card services may be restricted if re-KYC is overdue beyond the RBI grace period.',
  'KYC_DOCUMENTATION', 'en', 'policy_doc', 'pnb/kyc-v1', DATE '2026-01-01'),
-- Autopay
 ('PNB card autopay can be set as a standing instruction from any PNB account for either the minimum amount due or the total amount due, debited on the due date. Per RBI e-mandate rules, autopay from other banks'' accounts uses NACH and takes 2-3 working days to register. Failed autopay retries once the next day.',
  'AUTOPAY_BILL_PAYMENT', 'en', 'policy_doc', 'pnb/autopay-v1', DATE '2026-01-01'),
-- Cash advance
 ('Cash advance on PNB credit cards is capped at 20-40% of the credit limit by variant. Cash withdrawals attract a 2.5% fee (minimum Rs 500) and finance charges from the withdrawal date with no interest-free period.',
  'CASH_ADVANCE_ATM', 'en', 'policy_doc', 'pnb/cash-advance-v1', DATE '2026-01-01'),
-- Insurance
 ('Select PNB card variants include complimentary insurance: air-accident cover, purchase protection (up to 90 days from purchase) and lost-card liability cover. Claims are filed with the partner insurer within 30 days of the incident with the card statement and incident proof; the card centre shares the claim form on request.',
  'INSURANCE_ON_CARD', 'en', 'policy_doc', 'pnb/insurance-v1', DATE '2026-01-01'),
-- Loan on card
 ('Pre-approved loan on card offers convert unused PNB credit limit into an instant loan credited to the customer''s account, repayable in 12-36 EMIs at approximately 14-17% p.a. with a 1-2% processing fee. Eligibility appears in PNB ONE; no documents are needed for pre-approved offers.',
  'LOAN_ON_CARD', 'en', 'policy_doc', 'pnb/loc-v1', DATE '2026-01-01'),
-- Closure
 ('PNB card closure requests are honoured within 7 working days per RBI Master Direction (2022); failure obliges the bank to pay Rs 500 per day of delay. Closure requires zero outstanding; residual reward points can be redeemed within 30 days of the closure request. A No-Objection Certificate is issued after closure.',
  'CARD_CLOSURE', 'en', 'policy_doc', 'pnb/closure-v1', DATE '2026-01-01'),
-- CVV / details
 ('PNB virtual card details (number, expiry, CVV) are visible in PNB ONE under Cards > View Details after app-PIN authentication. PNB never asks for CVV/OTP/PIN by phone, SMS or email — treat any such request as phishing and report it.',
  'CVV_CARD_DETAILS', 'en', 'faq', 'pnb/virtual-card', DATE '2026-01-01'),
-- Online declines
 ('Common causes for online declines on PNB cards: e-commerce usage disabled (enable in PNB ONE usage controls), 3-D Secure OTP delayed (retry after 2 minutes or use app-based approval), merchant tokenisation pending (per RBI, retokenise the saved card), or per-transaction limit breached. Money debited for a failed transaction auto-reverses within 5-7 working days.',
  'ONLINE_TXN_DECLINE', 'en', 'faq', 'pnb/online-declines', DATE '2026-01-01'),
-- Merchant dispute / refunds
 ('Merchant refunds to PNB cards post within 5-7 working days of the merchant processing them. If a promised refund does not appear within 10 working days, the card centre can raise a chargeback with the merchant''s bank on the customer''s written confirmation.',
  'REFUND_STATUS', 'en', 'policy_doc', 'pnb/refunds-v1', DATE '2026-01-01'),
 ('For goods/services not delivered after payment on a PNB card, a "services not rendered" chargeback can be raised within 120 days of the transaction under network rules, after the customer has attempted resolution with the merchant (keep emails/screenshots as evidence).',
  'MERCHANT_DISPUTE', 'en', 'policy_doc', 'pnb/chargeback-v1', DATE '2026-01-01'),
-- Welcome kit
 ('PNB card welcome kits dispatch within 7 working days of approval via speed post with tracking SMS to the registered mobile. Kits returned undelivered after 2 attempts are held at the card centre for 60 days; re-dispatch can be requested after address confirmation.',
  'WELCOME_KIT_DISPATCH', 'en', 'faq', 'pnb/welcome-kit', DATE '2026-01-01'),
-- General / products
 ('PNB credit card portfolio (indicative): PNB RuPay Platinum (entry, lifetime free with conditions), PNB RuPay Select (premium RuPay with lounge access), PNB Visa Classic/Gold (core variants), PNB Visa Platinum (travel benefits) and PNB Visa Signature (invitation, concierge + premium lounges). Eligibility starts at age 21 with stable income; salaried applicants provide 3 months'' salary slips, self-employed provide ITR.',
  'GENERAL_ENQUIRY', 'en', 'policy_doc', 'pnb/products-v1', DATE '2026-01-01'),
 ('Applications for PNB credit cards can be made via PNB ONE, pnbindia.in, or any branch. Processing takes 7-10 working days after complete documentation. Application status is trackable with the reference number on the card services portal.',
  'GENERAL_ENQUIRY', 'en', 'faq', 'pnb/apply', DATE '2026-01-01'),
-- Complaints / escalation
 ('PNB grievance escalation path: Level 1 card customer care (1800 180 2345, resolution 7 working days); Level 2 Nodal Officer at the circle office; Level 3 Principal Nodal Officer, Head Office. If unresolved after 30 days, the customer may approach the RBI Banking Ombudsman via cms.rbi.org.in. Complaints are tracked with a unique grievance ID and SLA.',
  'COMPLAINT_ESCALATION', 'en', 'policy_doc', 'pnb/grievance-v1', DATE '2026-01-01');
