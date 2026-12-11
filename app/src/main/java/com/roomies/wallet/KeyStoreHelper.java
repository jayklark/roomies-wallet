package com.roomies.wallet;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;

public class KeyStoreHelper {

    private static final String PREFS = "wallet_keys";
    private final SharedPreferences prefs;
    private PrivateKey privateKey;
    private String address;

    public KeyStoreHelper(Context ctx) throws Exception {
        prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String pub = prefs.getString("pub", null);
        String priv = prefs.getString("priv", null);
        if (pub == null || priv == null) {
            KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
            gen.initialize(2048);
            KeyPair kp = gen.generateKeyPair();
            pub = Base64.encodeToString(kp.getPublic().getEncoded(), Base64.NO_WRAP);
            priv = Base64.encodeToString(kp.getPrivate().getEncoded(), Base64.NO_WRAP);
            prefs.edit().putString("pub", pub).putString("priv", priv).apply();
        }
        address = pub;
        privateKey = KeyFactory.getInstance("RSA").generatePrivate(
                new PKCS8EncodedKeySpec(Base64.decode(priv, Base64.NO_WRAP)));
    }

    public String getAddress() {
        return address;
    }

    public boolean isBanker() {
        return address.equals(BankerConfig.BANKER_ADDRESS);
    }

    public String sign(String data) throws Exception {
        Signature s = Signature.getInstance("SHA256withRSA");
        s.initSign(privateKey);
        s.update(data.getBytes("UTF-8"));
        return Base64.encodeToString(s.sign(), Base64.NO_WRAP);
    }

    public static boolean verify(String address, String data, String sig) {
        try {
            PublicKey pk = KeyFactory.getInstance("RSA").generatePublic(
                    new X509EncodedKeySpec(Base64.decode(address, Base64.NO_WRAP)));
            Signature s = Signature.getInstance("SHA256withRSA");
            s.initVerify(pk);
            s.update(data.getBytes("UTF-8"));
            return s.verify(Base64.decode(sig, Base64.NO_WRAP));
        } catch (Exception e) {
            return false;
        }
    }
}
