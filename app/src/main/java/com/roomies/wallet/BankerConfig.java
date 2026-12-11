package com.roomies.wallet;

public class BankerConfig {

    // Leave as is for a plain wallet with no banker.
    // To enable a banker: paste the banker's wallet address here (use "Copy my wallet address"
    // on the banker phone), then rebuild and install the new APK on every phone.
    public static final String BANKER_ADDRESS = "PASTE_BANKER_ADDRESS_HERE";

    public static final String MINT_SENDER = "MINT";

    // Largest single mint: GH₵ 100.00 in pesewas.
    public static final long MAX_MINT = 10000L;
}
