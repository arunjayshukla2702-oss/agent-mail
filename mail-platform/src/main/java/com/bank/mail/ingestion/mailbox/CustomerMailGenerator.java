package com.bank.mail.ingestion.mailbox;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Generates realistic PNB credit-card customer emails across the full 32-category
 * taxonomy (§3) for the dummy Outlook mailbox. Deterministic (seeded Random) so a
 * demo run is reproducible. Every mail carries {@code intendedCategory} ground
 * truth so the harness can score classification accuracy.
 *
 * <p>Deliberately included edge cases: PII in bodies (card numbers, PAN, Aadhaar,
 * phone, CVV — must come out masked), Hindi mails (§13), exact duplicates
 * (§15.1 #2 dedup) and thread replies (§5.3 append).
 */
@Component
public class CustomerMailGenerator {

    private static final String[] NAMES = {
            "Asha Kumar", "Rahul Verma", "Priya Sharma", "Amit Patel", "Sneha Reddy",
            "Vikram Singh", "Neha Gupta", "Rajesh Iyer", "Kavita Joshi", "Suresh Nair",
            "Pooja Mehta", "Arjun Malhotra", "Divya Pillai", "Manoj Tiwari", "Ritu Agarwal",
            "Sanjay Deshmukh", "Anita Bose", "Karan Kapoor", "Lakshmi Menon", "Deepak Chawla"
    };

    private static final String[] DOMAINS = {"gmail.com", "yahoo.in", "outlook.com", "rediffmail.com"};
    private static final String[] MERCHANTS = {"Amazon", "Flipkart", "Swiggy", "IRCTC", "BigBasket", "Myntra", "MakeMyTrip", "Zomato"};

    /** category → (subject, body) template pairs. Placeholders: {LAST4} {AMOUNT} {MERCHANT} {PHONE} */
    private static final Map<String, String[][]> TEMPLATES = new LinkedHashMap<>();

    static {
        put("CARD_BLOCK",
                p("URGENT: my card was stolen", "My PNB credit card was stolen from my bag yesterday evening. Please block the card ending {LAST4} immediately. My registered phone is {PHONE}."),
                p("Lost my credit card", "I have lost my PNB credit card somewhere in the market today. Kindly block my card {LAST4} and let me know the next steps."));
        put("CARD_ACTIVATION",
                p("Unable to activate new card", "I received my new PNB card last week but the activation is failing on PNB ONE app. Please help me activate card ending {LAST4}."),
                p("New card activation help", "How do I activate my replacement card? The activation OTP never arrives on {PHONE}."));
        put("PIN_ISSUES",
                p("Forgot PIN", "I forgot the PIN of my PNB credit card {LAST4}. Please guide me through a pin reset. Do NOT send pin on email."),
                p("PIN locked after wrong attempts", "My card PIN got locked after 3 wrong attempts at the ATM. Need a pin reset urgently."));
        put("CREDIT_LIMIT",
                p("Request for credit limit increase", "I have been using my PNB card for 3 years. Please consider a limit increase on my credit limit from 1 lakh to 2 lakh. I can share income documents."),
                p("Available limit query", "What is my available limit on card ending {LAST4}? The app shows a different credit limit than my statement."));
        put("TRANSACTION_DISPUTE",
                p("Unrecognized charge on my card", "There is an unrecognized transaction of Rs {AMOUNT} at {MERCHANT} on my card {LAST4}. I want to dispute this charge."),
                p("Duplicate charge complaint", "I was double charged Rs {AMOUNT} by {MERCHANT}. Please raise a dispute and reverse the duplicate charge."));
        put("FRAUD_REPORTING",
                p("FRAUD on my credit card", "Someone made unauthorized transactions of Rs {AMOUNT} on my card. I suspect fraud / phishing — I received a fake call asking for OTP. Please act immediately!"),
                p("Suspicious transactions - fraud", "I noticed suspicious unauthorised swipes at a petrol pump I never visited. This is fraud. Card ending {LAST4}."));
        put("STATEMENT_REQUEST",
                p("Need statement copy", "Please email me the statement of my PNB credit card {LAST4} for last month. The e-statement password is not working."),
                p("Old statement required for ITR", "I need my card statement for April-June for tax filing. Kindly send the statements."));
        put("REWARD_POINTS",
                p("Reward points not credited", "My reward points for last month's spends are not credited. Points balance still shows old value. Card {LAST4}."),
                p("How to redeem points", "I have 12,000 reward points. How do I redeem points against my statement balance?"));
        put("EMI_INSTALLMENTS",
                p("Convert purchase to EMI", "I bought a fridge for Rs {AMOUNT} at {MERCHANT}. Please convert it to 9-month EMI on my card."),
                p("EMI foreclosure request", "I want foreclosure of my running EMI on card {LAST4}. What are the charges?"));
        put("BALANCE_TRANSFER",
                p("Balance transfer enquiry", "I want a balance transfer of Rs {AMOUNT} from my other bank card to my PNB card. What is the process and interest?"),
                p("BT request", "Please process a balance transfer to my PNB card {LAST4}. Share the eligibility."));
        put("ADD_ON_CARD",
                p("Add-on card for my wife", "Please issue an add-on card on my account for my wife. What documents are needed?"),
                p("Addon card limit", "Can I set a separate limit for my add-on card? Primary card is {LAST4}."));
        put("INTERNATIONAL_USAGE",
                p("Enable international usage", "I am travelling to Dubai next week. Please enable international transactions on my card {LAST4}."),
                p("Card declined abroad", "My card was declined overseas at a hotel in Singapore even though international usage should be on."));
        put("CONTACTLESS_NFC",
                p("Tap to pay not working", "The contactless tap-to-pay on my card does not work at metro stations. NFC payments fail every time."),
                p("Disable contactless", "For safety I want to disable contactless payments on my card {LAST4}."));
        put("CHARGES_FEES",
                p("Annual fee charged wrongly", "I was told my card is lifetime free, but an annual fee of Rs {AMOUNT} appears in my statement. Please reverse this charge for the fee."),
                p("What is this GST charge", "There is a late payment fee plus GST on my statement. I paid on the due date. Please explain these charges."));
        put("CARD_REPLACEMENT",
                p("Damaged card replacement", "My card is damaged and not swiping. Please replace my card {LAST4} and dispatch a replacement."),
                p("Card expired", "My expired card has not been replaced yet. When will the replacement card arrive?"));
        put("ADDRESS_CONTACT_UPDATE",
                p("Update address", "I have moved to Pune. Please update address on my card account. New address: 12 FC Road, Pune 411004."),
                p("Update mobile number", "Please update mobile number on my card account to {PHONE}."));
        put("KYC_DOCUMENTATION",
                p("Re-KYC pending", "I got an SMS that my re-KYC is pending. My PAN is ABCDE1234F and Aadhaar is 1234 5678 9012. What do I submit and where?"),
                p("Update PAN on card account", "Please update PAN in my card records. I recently corrected my name in PAN."));
        put("AUTOPAY_BILL_PAYMENT",
                p("Autopay failed this month", "My autopay / auto debit for the card bill failed this month even though my account had balance. Why?"),
                p("Setup autopay", "Please help me set up autopay standing instruction for full statement amount from my PNB savings account."));
        put("CASH_ADVANCE_ATM",
                p("ATM cash withdrawal declined", "I tried a cash advance at a PNB ATM and it was declined. What is my cash limit on card {LAST4}?"),
                p("Cash advance fee query", "How much is the cash advance fee for ATM withdrawal of Rs {AMOUNT} on my credit card?"));
        put("INSURANCE_ON_CARD",
                p("Insurance claim on card", "My card comes with purchase protection insurance. My new phone was damaged — how do I file a claim status request?"),
                p("Travel insurance cover", "Does my PNB card include travel insurance for international trips? Need the policy details."));
        put("LOAN_ON_CARD",
                p("Pre-approved loan on card", "I got an SMS about an instant loan on card offer. What is the interest rate for a loan on card of Rs {AMOUNT}?"),
                p("Loan against card query", "Am I eligible for loan on card? Card ending {LAST4}."));
        put("CARD_CLOSURE",
                p("Close my credit card", "I want card closure for my PNB card {LAST4}. There is no outstanding. Please close the card and send NOC."),
                p("Cancel my card", "Please cancel my card. I no longer need it. Confirm the closure process and any charges."));
        put("CVV_CARD_DETAILS",
                p("Virtual card CVV not visible", "I cannot see my virtual card CVV in the PNB ONE app. The card details page keeps loading."),
                p("CVV not readable", "The CVV on my new card is scratched and not readable. What should I do?"));
        put("ONLINE_TXN_DECLINE",
                p("Online payment declined", "My online transaction failed at {MERCHANT} — 3DS OTP not received on {PHONE}. Money not debited but order failed twice."),
                p("Card declined on website", "Payment keeps getting declined on {MERCHANT} website. Tokenization issue? Card {LAST4}."));
        put("MERCHANT_DISPUTE",
                p("Merchant not refunding", "I returned a product to {MERCHANT} 20 days ago and the merchant refund is still pending. Service not rendered — please raise a chargeback."),
                p("Paid but service not provided", "I paid Rs {AMOUNT} to a travel merchant and the booking was never confirmed. Raise a merchant dispute."));
        put("REFUND_STATUS",
                p("Refund not credited", "{MERCHANT} says a refund of Rs {AMOUNT} was processed 10 days ago but the refund is not credited to my card yet."),
                p("Partial refund missing", "I received only a partial refund from {MERCHANT}. Where is the remaining refund?"));
        put("WELCOME_KIT_DISPATCH",
                p("Welcome kit not delivered", "I was approved for a PNB card 3 weeks ago but the welcome kit is not delivered yet. Card not received. Please track dispatch."),
                p("Damaged welcome kit", "My welcome kit arrived torn/open. For safety please re-dispatch the card."));
        put("REWARD_CATALOGUE",
                p("Voucher not received", "I redeemed points for a {MERCHANT} voucher from the reward catalogue 2 weeks ago. Voucher not received yet, but points were deducted."),
                p("Catalogue item out of stock", "The item I want in the rewards catalog is always out of stock. Points deduction happened for a cancelled order — please recredit."));
        put("GENERAL_ENQUIRY",
                p("Eligibility enquiry", "I want information about PNB RuPay Select card eligibility. How do I apply and what documents are needed? This is a general enquiry."),
                p("Product information", "Please share information on the difference between PNB Visa Gold and Platinum cards. What is the process to upgrade?"));
        put("COMPLAINT_ESCALATION",
                p("Formal complaint - pathetic service", "This is a formal complaint. I have emailed 4 times with no resolution. If this is not resolved in 7 days I will escalate to the RBI Banking Ombudsman."),
                p("Escalation to grievance officer", "My issue is unresolved for a month. This is unacceptable. Escalate this complaint to your grievance / nodal officer immediately."));
        put("PRAISE_APPRECIATION",
                p("Thank you for quick help", "Thank you so much! Your team blocked my card within minutes and the replacement arrived in 2 days. Excellent service."),
                p("Appreciate the support", "I really appreciate the quick resolution of my dispute last week. Great service by the PNB cards team."));
        put("OTHER_UNCLASSIFIED",
                p("Query", "Hello, I had visited the branch yesterday regarding my account. The person told me to email here. Please call me back on {PHONE}."),
                p("(no subject)", "sent from my iphone — please see attached and revert."));
    }

    private static void put(String category, String[]... pairs) {
        TEMPLATES.put(category, pairs);
    }

    private static String[] p(String subject, String body) {
        return new String[] {subject, body};
    }

    /** Hindi samples (§13): detected as `hi`, ack goes out in Hindi. */
    private static final String[][] HINDI = {
            {"CARD_BLOCK", "कार्ड खो गया है", "नमस्ते, मेरा पीएनबी क्रेडिट कार्ड कल खो गया है। कृपया मेरा कार्ड तुरंत ब्लॉक करें और नया कार्ड जारी करें।"},
            {"STATEMENT_REQUEST", "स्टेटमेंट चाहिए", "कृपया मेरे क्रेडिट कार्ड का पिछले महीने का स्टेटमेंट ईमेल करें। धन्यवाद।"},
            {"REWARD_POINTS", "रिवॉर्ड पॉइंट्स", "मेरे रिवॉर्ड पॉइंट्स अभी तक क्रेडिट नहीं हुए हैं। कृपया जांच करें।"},
            {"GENERAL_ENQUIRY", "जानकारी चाहिए", "मुझे पीएनबी रुपे कार्ड के बारे में जानकारी चाहिए। आवेदन कैसे करें?"}
    };

    /**
     * Generate {@code count} mails: every category covered, plus Hindi mails,
     * exact duplicates and thread replies mixed in. Deterministic for a given seed.
     */
    public List<StubMailMessage> generate(int count, long seed) {
        Random rnd = new Random(seed);
        List<StubMailMessage> out = new ArrayList<>(count);
        List<String> categories = new ArrayList<>(TEMPLATES.keySet());

        int special = Math.min(count / 20 + 4, 9);      // hindi + dupes + thread replies
        int base = count - special;

        // 1. Round-robin all 32 categories first (full coverage), then weighted repeats.
        for (int i = 0; i < base; i++) {
            String category = i < categories.size()
                    ? categories.get(i)
                    : categories.get(rnd.nextInt(categories.size()));
            out.add(mail(category, rnd, i, count));
        }

        // 2. Hindi mails (language detection + Hindi ack).
        int hindiCount = Math.min(4, special);
        for (int i = 0; i < hindiCount; i++) {
            String[] h = HINDI[i % HINDI.length];
            StubMailMessage m = shell(rnd, base + i, count);
            m.setSubject(h[1]);
            m.setBody(h[2]);
            m.setIntendedCategory(h[0]);
            out.add(m);
        }

        int cursor = base + hindiCount;

        // 3. Exact duplicates of earlier mails (same message id + receivedAt → §15.4 dedup).
        int dupes = Math.min(2, count - cursor);
        for (int i = 0; i < dupes && !out.isEmpty(); i++) {
            StubMailMessage src = out.get(rnd.nextInt(Math.min(base, out.size())));
            StubMailMessage dup = copy(src);
            out.add(dup);
            cursor++;
        }

        // 4. Thread replies reusing an earlier conversationId (§5.3 append path).
        while (cursor < count && !out.isEmpty()) {
            StubMailMessage src = out.get(rnd.nextInt(Math.min(base, out.size())));
            StubMailMessage reply = shell(rnd, cursor, count);
            reply.setFrom(src.getFrom());
            reply.setFromName(src.getFromName());
            reply.setConversationId(src.getConversationId());
            reply.setSubject("Re: " + src.getSubject());
            reply.setBody("Following up on my earlier email — any update on this? It has been a few days. "
                    + "Please treat this as urgent.");
            reply.setIntendedCategory(src.getIntendedCategory());
            // ensure the reply lands after the original in poll order
            reply.setReceivedAt(src.getReceivedAt().plusSeconds(3600));
            out.add(reply);
            cursor++;
        }
        return out;
    }

    private StubMailMessage mail(String category, Random rnd, int index, int total) {
        String[][] pairs = TEMPLATES.get(category);
        String[] pair = pairs[rnd.nextInt(pairs.length)];
        StubMailMessage m = shell(rnd, index, total);
        m.setSubject(fill(pair[0], rnd));
        m.setBody(fill(pair[1], rnd) + maybePiiTail(rnd));
        m.setIntendedCategory(category);
        return m;
    }

    private StubMailMessage shell(Random rnd, int index, int total) {
        String name = NAMES[rnd.nextInt(NAMES.length)];
        String email = name.toLowerCase().replace(' ', '.') + "@" + DOMAINS[rnd.nextInt(DOMAINS.length)];
        StubMailMessage m = new StubMailMessage();
        m.setInternetMessageId("gen-" + UUID.randomUUID());
        m.setConversationId("conv-" + UUID.randomUUID());
        m.setFrom(email);
        m.setFromName(name);
        m.setTo("support.cards@pnb.bank");
        // stagger oldest→newest so poll order is stable
        m.setReceivedAt(Instant.now().minusSeconds((long) (total - index) * 7));
        return m;
    }

    private String fill(String template, Random rnd) {
        return template
                .replace("{LAST4}", String.format("%04d", 1000 + rnd.nextInt(9000)))
                .replace("{AMOUNT}", String.valueOf(500 + rnd.nextInt(49500)))
                .replace("{MERCHANT}", MERCHANTS[rnd.nextInt(MERCHANTS.length)])
                .replace("{PHONE}", "9" + (100000000 + rnd.nextInt(900000000)));
    }

    /** Occasionally append raw PII so the masking layer visibly earns its keep. */
    private String maybePiiTail(Random rnd) {
        int roll = rnd.nextInt(10);
        if (roll == 0) {
            return " My full card number is 4111 1111 1111 " + String.format("%04d", 1000 + rnd.nextInt(9000)) + ".";
        }
        if (roll == 1) {
            return " For verification my PAN is FGHIJ5678K.";
        }
        if (roll == 2) {
            return " cvv 123 if you need it."; // customers really do this — must be stripped
        }
        return "";
    }

    private StubMailMessage copy(StubMailMessage src) {
        StubMailMessage m = new StubMailMessage();
        m.setInternetMessageId(src.getInternetMessageId());   // identical id ⇒ dedup must catch it
        m.setConversationId(src.getConversationId());
        m.setFrom(src.getFrom());
        m.setFromName(src.getFromName());
        m.setTo(src.getTo());
        m.setSubject(src.getSubject());
        m.setBody(src.getBody());
        m.setReceivedAt(src.getReceivedAt());
        m.setIntendedCategory(src.getIntendedCategory());
        return m;
    }
}
