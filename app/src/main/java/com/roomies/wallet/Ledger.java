package com.roomies.wallet;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Ledger {

    private final LedgerDb db;

    public Ledger(LedgerDb db) {
        this.db = db;
    }

    public synchronized long balanceOf(String address) {
        long bal = Money.START_BALANCE;
        for (Tx t : db.all()) {
            if (!t.isMint() && t.from.equals(address)) bal -= t.amount;
            if (t.to.equals(address)) bal += t.amount;
        }
        return bal;
    }

    // Next sequence number for normal payments from this address.
    public synchronized long nextSeq(String address) {
        long max = 0;
        for (Tx t : db.all()) {
            if (!t.isMint() && t.from.equals(address) && t.seq > max) max = t.seq;
        }
        return max + 1;
    }

    // Next sequence number for mints (all signed by the banker).
    public synchronized long nextMintSeq() {
        long max = 0;
        for (Tx t : db.all()) {
            if (t.isMint() && t.seq > max) max = t.seq;
        }
        return max + 1;
    }

    // Returns null if accepted, otherwise a reason it was rejected.
    public synchronized String accept(Tx t) {
        if (db.has(t.id)) return "duplicate";
        if (t.amount <= 0) return "bad amount";

        if (t.isMint()) {
            if (t.amount > BankerConfig.MAX_MINT) return "mint too large";
            if (!KeyStoreHelper.verify(BankerConfig.BANKER_ADDRESS, t.signedData(), t.sig)) {
                return "mint not signed by banker";
            }
            if (t.seq != nextMintSeq()) return "wrong mint sequence";
            db.insert(t);
            return null;
        }

        if (t.from.equals(t.to)) return "cannot pay yourself";
        if (!KeyStoreHelper.verify(t.from, t.signedData(), t.sig)) return "bad signature";
        if (t.seq != nextSeq(t.from)) return "wrong sequence";
        if (balanceOf(t.from) < t.amount) return "insufficient balance";
        db.insert(t);
        return null;
    }

    public synchronized Map<String, Long> allBalances() {
        Map<String, Long> m = new HashMap<>();
        for (Tx t : db.all()) {
            if (!t.isMint() && !m.containsKey(t.from)) m.put(t.from, Money.START_BALANCE);
            if (!m.containsKey(t.to)) m.put(t.to, Money.START_BALANCE);
            if (!t.isMint()) m.put(t.from, m.get(t.from) - t.amount);
            m.put(t.to, m.get(t.to) + t.amount);
        }
        return m;
    }

    public List<Tx> history() {
        return db.all();
    }
}
