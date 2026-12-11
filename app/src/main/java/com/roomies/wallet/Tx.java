package com.roomies.wallet;

import org.json.JSONException;
import org.json.JSONObject;

import java.security.MessageDigest;

public class Tx {
    public String from;
    public String to;
    public long amount;   // pesewas
    public long seq;      // 1, 2, 3... per sender (per banker for mints)
    public long time;
    public String sig;
    public String id;

    public boolean isMint() {
        return BankerConfig.MINT_SENDER.equals(from);
    }

    public String signedData() {
        return from + "|" + to + "|" + amount + "|" + seq + "|" + time;
    }

    public void computeId() throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] h = md.digest((signedData() + "|" + sig).getBytes("UTF-8"));
        StringBuilder sb = new StringBuilder();
        for (byte b : h) sb.append(String.format("%02x", b));
        id = sb.toString();
    }

    public JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("from", from);
        o.put("to", to);
        o.put("amount", amount);
        o.put("seq", seq);
        o.put("time", time);
        o.put("sig", sig);
        return o;
    }

    public static Tx fromJson(JSONObject o) throws Exception {
        Tx t = new Tx();
        t.from = o.getString("from");
        t.to = o.getString("to");
        t.amount = o.getLong("amount");
        t.seq = o.getLong("seq");
        t.time = o.getLong("time");
        t.sig = o.getString("sig");
        t.computeId();
        return t;
    }
}
