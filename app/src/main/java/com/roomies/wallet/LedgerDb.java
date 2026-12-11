package com.roomies.wallet;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

public class LedgerDb extends SQLiteOpenHelper {

    public LedgerDb(Context ctx) {
        super(ctx, "ledger.db", null, 1);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE tx (id TEXT PRIMARY KEY, sender TEXT, receiver TEXT, "
                + "amount INTEGER, seq INTEGER, time INTEGER, sig TEXT)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int o, int n) { }

    public synchronized boolean has(String id) {
        Cursor c = getReadableDatabase().rawQuery("SELECT 1 FROM tx WHERE id=?", new String[]{id});
        boolean r = c.moveToFirst();
        c.close();
        return r;
    }

    public synchronized void insert(Tx t) {
        ContentValues v = new ContentValues();
        v.put("id", t.id);
        v.put("sender", t.from);
        v.put("receiver", t.to);
        v.put("amount", t.amount);
        v.put("seq", t.seq);
        v.put("time", t.time);
        v.put("sig", t.sig);
        getWritableDatabase().insertWithOnConflict("tx", null, v, SQLiteDatabase.CONFLICT_IGNORE);
    }

    public synchronized List<Tx> all() {
        List<Tx> list = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT id, sender, receiver, amount, seq, time, sig FROM tx ORDER BY time ASC", null);
        while (c.moveToNext()) {
            Tx t = new Tx();
            t.id = c.getString(0);
            t.from = c.getString(1);
            t.to = c.getString(2);
            t.amount = c.getLong(3);
            t.seq = c.getLong(4);
            t.time = c.getLong(5);
            t.sig = c.getString(6);
            list.add(t);
        }
        c.close();
        return list;
    }
}
