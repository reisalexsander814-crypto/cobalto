package com.winlator.cmod.xos;

import android.content.Context;
import android.util.Log;

import com.winlator.cmod.container.Container;
import com.winlator.cmod.core.FileUtils;
import com.winlator.cmod.core.MSLink;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Põe na área de trabalho do Windows virtual o que se espera de um PC novo: navegador, loja e programas simples.
 * Roda uma vez por versão desta lista: o ícone que a pessoa apagar não volta a cada abertura.
 */
public final class ProgramasBasicos {
    public static final String LOJA = "Loja de programas";
    private static final String VERSAO = "1";
    private static final String PASTA = "C:/X-OS/";
    private static final String NAVEGADOR = "C:/PaleMoon/palemoon.exe";
    private static final String SISTEMA = "C:/windows/system32/";

    private ProgramasBasicos() {}

    public static void instalar(Context contexto, Container ambiente) {
        File marca = new File(ambiente.getRootDir(), ".xos_programas");
        if (marca.isFile() && VERSAO.equals(FileUtils.readString(marca).trim())) return;
        File c = new File(ambiente.getRootDir(), ".wine/drive_c");
        File mesa = ambiente.getDesktopDir();
        File pasta = new File(c, "X-OS");
        if ((!mesa.isDirectory() && !mesa.mkdirs()) || (!pasta.isDirectory() && !pasta.mkdirs())) return;
        try {
            for (String nome : new String[]{"loja.html", "loja.ico", "calc.ico", "calc.exe"}) copiar(contexto, "xos/" + nome, new File(pasta, nome));
            if (new File(c, "PaleMoon/palemoon.exe").isFile()) {
                atalho(mesa, "Navegador", NAVEGADOR, null, NAVEGADOR);
                atalho(mesa, LOJA, NAVEGADOR, "file:///C:/X-OS/loja.html", PASTA + "loja.ico");
            }
            atalho(mesa, "Arquivos", "C:/windows/wfm.exe", null, "C:/windows/wfm.exe");
            atalho(mesa, "Bloco de notas", "C:/windows/notepad.exe", null, "C:/windows/notepad.exe");
            atalho(mesa, "WordPad", SISTEMA + "write.exe", null, SISTEMA + "write.exe");
            atalho(mesa, "Calculadora", PASTA + "calc.exe", null, PASTA + "calc.ico");
            atalho(mesa, "Campo minado", SISTEMA + "winemine.exe", null, SISTEMA + "winemine.exe");
            FileUtils.writeString(marca, VERSAO);
        } catch (IOException e) {
            // Sem a marca, tenta de novo na próxima abertura. O Windows abre do mesmo jeito.
            Log.w("XosProgramas", "Programas básicos não foram postos", e);
        }
    }

    private static void atalho(File mesa, String nome, String programa, String dados, String icone) {
        MSLink.Options o = new MSLink.Options();
        o.targetPath = programa;
        o.cmdArgs = dados;
        o.iconLocation = icone;
        MSLink.createFile(o, new File(mesa, nome + ".lnk"));
    }

    private static void copiar(Context contexto, String de, File para) throws IOException {
        try (InputStream e = contexto.getAssets().open(de); FileOutputStream s = new FileOutputStream(para)) {
            byte[] bloco = new byte[64 * 1024];
            for (int n; (n = e.read(bloco)) > 0; ) s.write(bloco, 0, n);
        }
    }
}
