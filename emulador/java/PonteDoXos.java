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
        if ("programas".equals(metodo)) return programas();
        if ("fim".equals(metodo)) return fim();
        return "estado".equals(metodo) ? PreparoServico.estado(getContext()) : null;
    }

    /** O Wine acabou sem a pessoa pedir: o Android encerrou o processo, ou o próprio programa fechou. */
    public static void anotarFim(android.content.Context contexto, int estado) {
        contexto.getSharedPreferences("xos_fim", android.content.Context.MODE_PRIVATE).edit()
            .putInt("estado", estado).putLong("quando", System.currentTimeMillis()).commit();
    }

    /** Como o motor terminou da última vez, pelo que o próprio Android registrou. */
    private Bundle fim() {
        Bundle b = new Bundle();
        android.content.SharedPreferences p = getContext().getSharedPreferences("xos_fim", android.content.Context.MODE_PRIVATE);
        b.putInt("wine_estado", p.getInt("estado", 0));
        b.putLong("wine_quando", p.getLong("quando", 0));
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            android.app.ActivityManager a = getContext().getSystemService(android.app.ActivityManager.class);
            for (android.app.ApplicationExitInfo i : a.getHistoricalProcessExitReasons(null, 0, 10)) {
                // Parado em segundo plano, sem programa aberto, é normal o Android encerrar.
                if (i.getImportance() > android.app.ActivityManager.RunningAppProcessInfo.IMPORTANCE_PERCEPTIBLE) continue;
                b.putInt("motivo", i.getReason());
                b.putLong("quando", i.getTimestamp());
                b.putString("detalhe", i.getDescription());
                break;
            }
        }
        return b;
    }

    /** Os atalhos que os instaladores deixam na área de trabalho do Windows virtual. */
    private Bundle programas() {
        java.util.ArrayList<String> nomes = new java.util.ArrayList<>(), caminhos = new java.util.ArrayList<>();
        java.util.ArrayList<Integer> ambientes = new java.util.ArrayList<>();
        for (com.winlator.cmod.container.Shortcut s : new com.winlator.cmod.container.ContainerManager(getContext()).loadShortcuts()) {
            // A lista do X-OS abre só o programa, sem o endereço da loja.
            if (ProgramasBasicos.LOJA.equals(s.name)) continue;
            nomes.add(s.name);
            caminhos.add(s.file.getPath());
            ambientes.add(s.container.id);
        }
        Bundle b = new Bundle();
        b.putStringArrayList("nomes", nomes);
        b.putStringArrayList("caminhos", caminhos);
        b.putIntegerArrayList("ambientes", ambientes);
        return b;
    }

    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    @Override public String getType(Uri u) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
