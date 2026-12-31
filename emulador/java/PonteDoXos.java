package com.winlator.cmod.xos;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;

/** Por aqui o X-OS pergunta como está a emulação. Só aplicativos com a mesma assinatura chegam: ver o manifesto. */
public class PonteDoXos extends ContentProvider {
    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Bundle call(String metodo, String arg, Bundle extras) {
        // call() não passa pela conferência de leitura e escrita do Android, então confere aqui.
        getContext().enforceCallingPermission("io.xos.permission.MOTOR", "Só o X-OS");
        return "estado".equals(metodo) ? PreparoServico.estado(getContext()) : null;
    }

    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    @Override public String getType(Uri u) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
