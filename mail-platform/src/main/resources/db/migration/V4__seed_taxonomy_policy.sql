-- =============================================================================
--  V4 — Seed: 32-category taxonomy, default approval policy + operation mode,
--       a default operator account (§3, §11A, §12)
-- =============================================================================

INSERT INTO category (code, display_name, default_priority, sort_order) VALUES
 ('CARD_BLOCK',             'Card Block / Unblock',       'HIGH',     1),
 ('CARD_ACTIVATION',        'Card Activation',            'MEDIUM',   2),
 ('PIN_ISSUES',             'PIN Issues',                 'MEDIUM',   3),
 ('CREDIT_LIMIT',           'Credit Limit',               'MEDIUM',   4),
 ('TRANSACTION_DISPUTE',    'Transaction Dispute',        'HIGH',     5),
 ('FRAUD_REPORTING',        'Fraud Reporting',            'CRITICAL', 6),
 ('STATEMENT_REQUEST',      'Statement Request',          'LOW',      7),
 ('REWARD_POINTS',          'Reward Points',              'LOW',      8),
 ('EMI_INSTALLMENTS',       'EMI / Installments',         'MEDIUM',   9),
 ('BALANCE_TRANSFER',       'Balance Transfer',           'MEDIUM',  10),
 ('ADD_ON_CARD',            'Add-on Card',                'MEDIUM',  11),
 ('INTERNATIONAL_USAGE',    'International Usage',         'MEDIUM',  12),
 ('CONTACTLESS_NFC',        'Contactless / NFC',          'LOW',     13),
 ('CHARGES_FEES',           'Charges & Fees',             'LOW',     14),
 ('CARD_REPLACEMENT',       'Card Replacement',           'MEDIUM',  15),
 ('ADDRESS_CONTACT_UPDATE', 'Address / Contact Update',   'LOW',     16),
 ('KYC_DOCUMENTATION',      'KYC / Documentation',        'MEDIUM',  17),
 ('AUTOPAY_BILL_PAYMENT',   'Autopay / Bill Payment',     'MEDIUM',  18),
 ('CASH_ADVANCE_ATM',       'Cash Advance / ATM',         'MEDIUM',  19),
 ('INSURANCE_ON_CARD',      'Insurance on Card',          'MEDIUM',  20),
 ('LOAN_ON_CARD',           'Loan on Card',               'MEDIUM',  21),
 ('CARD_CLOSURE',           'Card Closure',               'MEDIUM',  22),
 ('CVV_CARD_DETAILS',       'CVV / Card Details',         'LOW',     23),
 ('ONLINE_TXN_DECLINE',     'Online Transaction Decline', 'MEDIUM',  24),
 ('MERCHANT_DISPUTE',       'Merchant Dispute',           'HIGH',    25),
 ('REFUND_STATUS',          'Refund Status',              'MEDIUM',  26),
 ('WELCOME_KIT_DISPATCH',   'Welcome Kit / Dispatch',     'LOW',     27),
 ('REWARD_CATALOGUE',       'Reward Catalogue',           'LOW',     28),
 ('GENERAL_ENQUIRY',        'General Enquiry',            'LOW',     29),
 ('COMPLAINT_ESCALATION',   'Complaint / Escalation',     'CRITICAL',30),
 ('PRAISE_APPRECIATION',    'Praise / Appreciation',      'LOW',     31),
 ('OTHER_UNCLASSIFIED',     'Other / Unclassified',       'LOW',     32);

-- Default approval policy per category (§12). default_mode = MANUAL in Phase 1.
-- max_mode_allowed encodes the policy ceiling: fraud / complaint / legal stay MANUAL forever.
INSERT INTO approval_policy
    (category_code, auto_ack, default_mode, max_mode_allowed, min_approver_level, requires_two_eye, reopen_window_days, sla_hours)
VALUES
 ('CARD_BLOCK',             true, 'MANUAL', 'SEMI_AUTO', 'MONITORING', false, 30,  4),
 ('CARD_ACTIVATION',        true, 'MANUAL', 'SEMI_AUTO', 'MONITORING', false, 14,  8),
 ('PIN_ISSUES',             true, 'MANUAL', 'SEMI_AUTO', 'MONITORING', false, 14,  8),
 ('CREDIT_LIMIT',           true, 'MANUAL', 'SEMI_AUTO', 'SEMI_TECH',  false, 30,  8),
 ('TRANSACTION_DISPUTE',    true, 'MANUAL', 'SEMI_AUTO', 'SEMI_TECH',  false, 60,  4),
 ('FRAUD_REPORTING',        true, 'MANUAL', 'MANUAL',    'TECH',       true,  90,  2),
 ('STATEMENT_REQUEST',      true, 'MANUAL', 'AUTO',      'MONITORING', false, 14, 24),
 ('REWARD_POINTS',          true, 'MANUAL', 'AUTO',      'MONITORING', false, 30, 24),
 ('EMI_INSTALLMENTS',       true, 'MANUAL', 'SEMI_AUTO', 'SEMI_TECH',  false, 30,  8),
 ('BALANCE_TRANSFER',       true, 'MANUAL', 'SEMI_AUTO', 'SEMI_TECH',  false, 30,  8),
 ('ADD_ON_CARD',            true, 'MANUAL', 'SEMI_AUTO', 'MONITORING', false, 30,  8),
 ('INTERNATIONAL_USAGE',    true, 'MANUAL', 'SEMI_AUTO', 'MONITORING', false, 30,  8),
 ('CONTACTLESS_NFC',        true, 'MANUAL', 'AUTO',      'MONITORING', false, 14, 24),
 ('CHARGES_FEES',           true, 'MANUAL', 'SEMI_AUTO', 'MONITORING', false, 30, 24),
 ('CARD_REPLACEMENT',       true, 'MANUAL', 'SEMI_AUTO', 'MONITORING', false, 30,  8),
 ('ADDRESS_CONTACT_UPDATE', true, 'MANUAL', 'AUTO',      'MONITORING', false, 14, 24),
 ('KYC_DOCUMENTATION',      true, 'MANUAL', 'SEMI_AUTO', 'SEMI_TECH',  false, 30,  8),
 ('AUTOPAY_BILL_PAYMENT',   true, 'MANUAL', 'SEMI_AUTO', 'MONITORING', false, 30,  8),
 ('CASH_ADVANCE_ATM',       true, 'MANUAL', 'SEMI_AUTO', 'MONITORING', false, 30,  8),
 ('INSURANCE_ON_CARD',      true, 'MANUAL', 'SEMI_AUTO', 'SEMI_TECH',  false, 60,  8),
 ('LOAN_ON_CARD',           true, 'MANUAL', 'SEMI_AUTO', 'SEMI_TECH',  false, 60,  8),
 ('CARD_CLOSURE',           true, 'MANUAL', 'SEMI_AUTO', 'SEMI_TECH',  false, 60,  8),
 ('CVV_CARD_DETAILS',       true, 'MANUAL', 'AUTO',      'MONITORING', false, 14, 24),
 ('ONLINE_TXN_DECLINE',     true, 'MANUAL', 'SEMI_AUTO', 'MONITORING', false, 14,  8),
 ('MERCHANT_DISPUTE',       true, 'MANUAL', 'SEMI_AUTO', 'SEMI_TECH',  false, 60,  4),
 ('REFUND_STATUS',          true, 'MANUAL', 'SEMI_AUTO', 'SEMI_TECH',  false, 30,  8),
 ('WELCOME_KIT_DISPATCH',   true, 'MANUAL', 'AUTO',      'MONITORING', false, 14, 24),
 ('REWARD_CATALOGUE',       true, 'MANUAL', 'AUTO',      'MONITORING', false, 30, 24),
 ('GENERAL_ENQUIRY',        true, 'MANUAL', 'AUTO',      'MONITORING', false, 14, 24),
 ('COMPLAINT_ESCALATION',   true, 'MANUAL', 'MANUAL',    'TECH',       true,  90,  2),
 ('PRAISE_APPRECIATION',    true, 'MANUAL', 'AUTO',      'MONITORING', false,  7, 24),
 ('OTHER_UNCLASSIFIED',     true, 'MANUAL', 'MANUAL',    'MONITORING', false, 14, 24);

-- Phase 1: every category operates in MANUAL mode.
INSERT INTO operation_mode_config (category_code, mode, auto_confidence_threshold)
SELECT code, 'MANUAL', 0.90 FROM category;

-- A default operator so the dev UI/API has an actor for audit records.
INSERT INTO user_account (id, username, email, full_name, role, level, active) VALUES
 ('00000000-0000-0000-0000-000000000001', 'system',     'system@bank.local',    'System',          'ADMIN',      'TECH',       true),
 ('00000000-0000-0000-0000-000000000002', 'priya.m',    'priya.m@bank.local',   'Priya (Monitoring)','MONITORING','MONITORING', true),
 ('00000000-0000-0000-0000-000000000003', 'raghav.t',   'raghav.t@bank.local',  'Raghav (Tech)',    'TECH',       'TECH',       true);
