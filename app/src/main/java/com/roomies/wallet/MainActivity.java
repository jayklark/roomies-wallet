package com.roomies.wallet;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.List;

public class MainActivity extends AppCompatActivity implements PeerService.Listener {

    private KeyStoreHelper keys;
    private Ledger ledger;
    private PeerService peers;
    private WifiManager.MulticastLock lock;

    private TextView balanceView, statusView, historyView;
    private EditText toAddress, amountField, mintTo, mintAmount;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_main);

        balanceView = (TextView) findViewById(R.id.balance);
        statusView = (TextView) findViewById(R.id.status);
        historyView = (TextView) findViewById(R.id.history);
        toAddress = (EditText) findViewById(R.id.toAddress);
        amountField = (EditText) findViewById(R.id.amount);
        mintTo = (EditText) findViewById(R.id.mintTo);
        mintAmount = (EditText) findViewById(R.id.mintAmount);

        try {
            keys = new KeyStoreHelper(this);
        } catch (Exception e) {
            statusView.setText("Key error: " + e.getMessage());
            return;
        }
        ledger = new Ledger(new LedgerDb(this));

        // Only the banker phone sees the Mint section.
        if (keys.isBanker()) {
            findViewById(R.id.mintBox).setVisibility(View.VISIBLE);
        }

        WifiManager wm = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        lock = wm.createMulticastLock("roomieswallet");
        lock.setReferenceCounted(true);
        lock.acquire();

        ((Button) findViewById(R.id.copyAddress)).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                cm.setPrimaryClip(ClipData.newPlainText("wallet", keys.getAddress()));
                Toast.makeText(MainActivity.this, "Address copied", Toast.LENGTH_SHORT).show();
            }
        });

        ((Button) findViewById(R.id.send)).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { send(); }
        });

        ((Button) findViewById(R.id.mintButton)).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { mint(); }
        });

        peers = new PeerService(this, ledger, keys.getAddress(), this);
        peers.start();
        refresh();
    }

    private void send() {
        String to = toAddress.getText().toString().trim();
        long amount = Money.parse(amountField.getText().toString());
        if (to.isEmpty() || amount < 0) {
            Toast.makeText(this, "Enter an address and a valid amount", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            Tx t = new Tx();
            t.from = keys.getAddress();
            t.to = to;
            t.amount = amount;
            t.seq = ledger.nextSeq(t.from);
            t.time = System.currentTimeMillis();
            t.sig = keys.sign(t.signedData());
            t.computeId();
            String err = ledger.accept(t);
            if (err != null) {
                Toast.makeText(this, "Rejected: " + err, Toast.LENGTH_LONG).show();
                return;
            }
            amountField.setText("");
            toAddress.setText("");
            Toast.makeText(this, "Sent " + Money.format(amount), Toast.LENGTH_SHORT).show();
            refresh();
            peers.syncAll();
        } catch (Exception e) {
            Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    // Banker only: creates new money for a roommate.
    private void mint() {
        if (!keys.isBanker()) {
            Toast.makeText(this, "Only the banker can mint", Toast.LENGTH_SHORT).show();
            return;
        }
        String to = mintTo.getText().toString().trim();
        long amount = Money.parse(mintAmount.getText().toString());
        if (to.isEmpty() || amount < 0) {
            Toast.makeText(this, "Enter an address and a valid amount", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            Tx t = new Tx();
            t.from = BankerConfig.MINT_SENDER;
            t.to = to;
            t.amount = amount;
            t.seq = ledger.nextMintSeq();
            t.time = System.currentTimeMillis();
            t.sig = keys.sign(t.signedData());
            t.computeId();
            String err = ledger.accept(t);
            if (err != null) {
                Toast.makeText(this, "Rejected: " + err, Toast.LENGTH_LONG).show();
                return;
            }
            mintAmount.setText("");
            mintTo.setText("");
            Toast.makeText(this, "Created " + Money.format(amount), Toast.LENGTH_SHORT).show();
            refresh();
            peers.syncAll();
        } catch (Exception e) {
            Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private String shortName(String addr) {
        if (BankerConfig.MINT_SENDER.equals(addr)) return "Bank";
        if (addr.equals(keys.getAddress())) return "You";
        return "..." + addr.substring(Math.max(0, addr.length() - 8));
    }

    private void refresh() {
        runOnUiThread(new Runnable() {
            public void run() {
                balanceView.setText(Money.format(ledger.balanceOf(keys.getAddress())));
                StringBuilder sb = new StringBuilder();
                List<Tx> list = ledger.history();
                for (int i = list.size() - 1; i >= 0; i--) {
                    Tx t = list.get(i);
                    sb.append(shortName(t.from)).append(" -> ").append(shortName(t.to))
                      .append("  ").append(Money.format(t.amount)).append("\n");
                }
                historyView.setText(sb.toString());
            }
        });
    }

    @Override
    public void onLedgerChanged() { refresh(); }

    @Override
    public void onStatus(final String text) {
        runOnUiThread(new Runnable() {
            public void run() { statusView.setText(text); }
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (peers != null) peers.stop();
        if (lock != null && lock.isHeld()) lock.release();
    }
}
