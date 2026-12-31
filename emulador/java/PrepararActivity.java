package com.winlator.cmod.xos;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;

import java.util.ArrayList;

/** Sem tela própria: pede as permissões por cima do X-OS, começa o preparo e sai. */
public class PrepararActivity extends Activity {
    @Override
    protected void onCreate(Bundle salvo) {
        super.onCreate(salvo);
        if (salvo != null) return;
        ArrayList<String> faltam = new ArrayList<>();
        String[] querer = Build.VERSION.SDK_INT >= 33
            ? new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE, Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.POST_NOTIFICATIONS}
            : new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE, Manifest.permission.READ_EXTERNAL_STORAGE};
        for (String p : querer) if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) faltam.add(p);
        if (faltam.isEmpty()) comecar();
        else requestPermissions(faltam.toArray(new String[0]), 1);
    }

    /** Sem a permissão de arquivos o preparo também funciona; só os programas guardados no celular não abrem. */
    @Override
    public void onRequestPermissionsResult(int codigo, String[] permissoes, int[] respostas) {
        comecar();
    }

    private void comecar() {
        startForegroundService(new Intent(this, PreparoServico.class));
        finish();
        overridePendingTransition(0, 0);
    }
}
