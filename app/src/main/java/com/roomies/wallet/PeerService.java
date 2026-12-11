package com.roomies.wallet;

import android.content.Context;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;

import org.json.JSONArray;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;

public class PeerService {

    public interface Listener {
        void onLedgerChanged();
        void onStatus(String text);
    }

    private static final String SERVICE_TYPE = "_roomieswallet._tcp.";

    private final Context ctx;
    private final Ledger ledger;
    private final Listener listener;
    private final String myAddress;
    private NsdManager nsd;
    private ServerSocket server;
    private volatile boolean running;
    private NsdManager.RegistrationListener regListener;
    private NsdManager.DiscoveryListener discListener;

    public PeerService(Context ctx, Ledger ledger, String myAddress, Listener l) {
        this.ctx = ctx;
        this.ledger = ledger;
        this.myAddress = myAddress;
        this.listener = l;
    }

    public void start() {
        running = true;
        try {
            server = new ServerSocket(0);
        } catch (Exception e) {
            listener.onStatus("Could not open a port");
            return;
        }
        new Thread(new Runnable() {
            public void run() { acceptLoop(); }
        }).start();

        nsd = (NsdManager) ctx.getSystemService(Context.NSD_SERVICE);
        registerService();
        discoverServices();
        listener.onStatus("Looking for roommates on this Wi-Fi...");
    }

    public void stop() {
        running = false;
        try { if (server != null) server.close(); } catch (Exception ignored) { }
        try { if (nsd != null && regListener != null) nsd.unregisterService(regListener); } catch (Exception ignored) { }
        try { if (nsd != null && discListener != null) nsd.stopServiceDiscovery(discListener); } catch (Exception ignored) { }
    }

    // Called after a new local transaction. Peers pick it up on their next sync.
    public void syncAll() {
        listener.onStatus("Waiting for roommates to sync...");
    }

    private String myServiceName() {
        return "wallet-" + Math.abs(myAddress.hashCode());
    }

    private void registerService() {
        NsdServiceInfo info = new NsdServiceInfo();
        info.setServiceName(myServiceName());
        info.setServiceType(SERVICE_TYPE);
        info.setPort(server.getLocalPort());
        regListener = new NsdManager.RegistrationListener() {
            public void onServiceRegistered(NsdServiceInfo i) { }
            public void onRegistrationFailed(NsdServiceInfo i, int e) { }
            public void onServiceUnregistered(NsdServiceInfo i) { }
            public void onUnregistrationFailed(NsdServiceInfo i, int e) { }
        };
        nsd.registerService(info, NsdManager.PROTOCOL_DNS_SD, regListener);
    }

    private void discoverServices() {
        discListener = new NsdManager.DiscoveryListener() {
            public void onStartDiscoveryFailed(String t, int e) { }
            public void onStopDiscoveryFailed(String t, int e) { }
            public void onDiscoveryStarted(String t) { }
            public void onDiscoveryStopped(String t) { }
            public void onServiceLost(NsdServiceInfo i) { }

            public void onServiceFound(NsdServiceInfo found) {
                if (!found.getServiceType().startsWith("_roomieswallet")) return;
                if (found.getServiceName().equals(myServiceName())) return;
                nsd.resolveService(found, new NsdManager.ResolveListener() {
                    public void onResolveFailed(NsdServiceInfo i, int e) { }
                    public void onServiceResolved(final NsdServiceInfo r) {
                        new Thread(new Runnable() {
                            public void run() { connectTo(r.getHost(), r.getPort()); }
                        }).start();
                    }
                });
            }
        };
        nsd.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, discListener);
    }

    private void acceptLoop() {
        while (running) {
            try {
                final Socket s = server.accept();
                new Thread(new Runnable() {
                    public void run() { talk(s); }
                }).start();
            } catch (Exception e) {
                return;
            }
        }
    }

    private void connectTo(InetAddress host, int port) {
        try {
            Socket s = new Socket(host, port);
            talk(s);
        } catch (Exception ignored) { }
    }

    // Both sides send their full list, then read the other's list.
    private void talk(Socket s) {
        try {
            s.setSoTimeout(8000);
            PrintWriter out = new PrintWriter(s.getOutputStream(), true);
            BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), "UTF-8"));

            JSONArray arr = new JSONArray();
            List<Tx> mine = ledger.history();
            for (Tx t : mine) arr.put(t.toJson());
            out.println(arr.toString());

            String line = in.readLine();
            if (line != null) {
                JSONArray theirs = new JSONArray(line);
                boolean changed = false;
                // Several passes so out-of-order items still land.
                for (int pass = 0; pass < 5; pass++) {
                    boolean progress = false;
                    for (int i = 0; i < theirs.length(); i++) {
                        Tx t = Tx.fromJson(theirs.getJSONObject(i));
                        if (ledger.accept(t) == null) {
                            progress = true;
                            changed = true;
                        }
                    }
                    if (!progress) break;
                }
                if (changed) {
                    listener.onLedgerChanged();
                    listener.onStatus("Synced with a roommate");
                }
            }
            s.close();
        } catch (Exception ignored) {
            try { s.close(); } catch (Exception e) { }
        }
    }
}
