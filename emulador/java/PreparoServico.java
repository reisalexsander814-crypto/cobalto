package com.winlator.cmod.xos;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.IBinder;
import android.util.Log;

import androidx.core.app.NotificationCompat;

import com.winlator.cmod.R;
import com.winlator.cmod.container.Container;
import com.winlator.cmod.container.ContainerManager;
import com.winlator.cmod.contentdialog.GraphicsDriverConfigDialog;
import com.winlator.cmod.contents.ContentProfile;
import com.winlator.cmod.contents.ContentsManager;
import com.winlator.cmod.contents.WineDownloader;
import com.winlator.cmod.core.DefaultVersion;
import com.winlator.cmod.core.FileUtils;
import com.winlator.cmod.core.GPUInformation;
import com.winlator.cmod.core.PerfilDoAparelho;
import com.winlator.cmod.xenvironment.ImageFs;
import com.winlator.cmod.xenvironment.ImageFsInstaller;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Prepara o Windows virtual sozinho: sistema de base, Proton e um ambiente ajustado a este aparelho.
 * Quem mostra o andamento é o X-OS, pela {@link PonteDoXos}. Se parar no meio, continua do que já está pronto.
 */
public class PreparoServico extends Service {
    private static final String TAG = "XosPreparo";
    private static final String CANAL = "preparo";
    private static final AtomicBoolean ocupado = new AtomicBoolean(false);
    private static volatile String fase = "parado";
    private static volatile float fracao = 0;
    private static volatile String erro = null;
    private static volatile int tentativas = 0;

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        NotificationManager avisos = getSystemService(NotificationManager.class);
        avisos.createNotificationChannel(new NotificationChannel(CANAL, "Preparo da emulação", NotificationManager.IMPORTANCE_LOW));
        Notification aviso = new NotificationCompat.Builder(this, CANAL).setSmallIcon(R.drawable.ic_stat_ab_gear_0011)
            .setContentTitle("X-OS: preparando a emulação").setContentText("Pode levar alguns minutos").setOngoing(true).setProgress(0, 0, true).build();
        startForeground(1002, aviso);
        if (ocupado.compareAndSet(false, true)) {
            erro = null;
            tentativas++;
            fracao = 0;
            fase = "sistema";
            new Thread(() -> {
                try {
                    preparar(getApplicationContext());
                    fase = "pronto";
                } catch (Exception e) {
                    Log.e(TAG, "Parou em " + fase, e);
                    erro = e.getMessage() != null ? e.getMessage() : e.toString();
                } finally {
                    ocupado.set(false);
                    stopForeground(true);
                    stopSelf();
                }
            }, TAG).start();
        }
        return START_NOT_STICKY;
    }

    static Bundle estado(Context contexto) {
        Bundle b = new Bundle();
        boolean ativo = ocupado.get();
        b.putBoolean("ativo", ativo);
        b.putString("fase", fase);
        b.putFloat("fracao", fracao);
        b.putString("erro", erro);
        b.putInt("tentativas", tentativas);
        // Enquanto prepara, o ambiente pode existir pela metade.
        b.putInt("ambiente", ativo ? 0 : ambientePronto(contexto));
        return b;
    }

    private static int ambientePronto(Context contexto) {
        ImageFs base = ImageFs.find(contexto);
        if (!base.isValid() || base.getVersion() < ImageFsInstaller.LATEST_VERSION) return 0;
        if (WineDownloader.getInstalledWineVersions(contexto).isEmpty()) return 0;
        List<Container> ambientes = new ContainerManager(contexto).getContainers();
        return ambientes.isEmpty() ? 0 : ambientes.get(0).id;
    }

    private static void preparar(Context contexto) throws IOException, JSONException {
        ImageFs base = ImageFs.find(contexto);
        if (!base.isValid() || base.getVersion() < ImageFsInstaller.LATEST_VERSION) {
            exigirEspaco(contexto, 3_000_000_000L);
            if (!ImageFsInstaller.instalarSemTela(contexto, p -> fracao = p)) throw new IOException("O sistema de base não foi instalado. Confira o espaço livre");
        }
        Log.i(TAG, "Sistema de base pronto");

        if (WineDownloader.getInstalledWineVersions(contexto).isEmpty()) {
            exigirEspaco(contexto, 1_500_000_000L);
            instalarProton(contexto);
        }
        List<String> versoes = WineDownloader.getInstalledWineVersions(contexto);
        if (versoes.isEmpty()) throw new IOException("O Proton não ficou instalado");
        Log.i(TAG, "Proton pronto: " + versoes);

        if (new ContainerManager(contexto).getContainers().isEmpty()) {
            fase = "ambiente";
            fracao = 0;
            criarAmbiente(contexto, versoes.get(0));
        }
        Log.i(TAG, "Ambiente pronto: " + ambientePronto(contexto) + "\n" + PerfilDoAparelho.resumo());
    }

    private static void exigirEspaco(Context contexto, long bytes) throws IOException {
        if (contexto.getFilesDir().getUsableSpace() < bytes)
            throw new IOException(String.format(new Locale("pt", "BR"), "Falta espaço: libere pelo menos %.1f GB", bytes / 1e9));
    }

    private static void instalarProton(Context contexto) throws IOException, JSONException {
        JSONObject ficha;
        try (InputStream e = contexto.getAssets().open("xos_proton.json")) {
            ficha = new JSONObject(new String(e.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
        }
        fase = "proton";
        fracao = 0;
        File pacote = new File(contexto.getFilesDir(), "xos-proton.wcp");
        baixar(ficha.getString("endereco"), pacote, ficha.getLong("tamanho"));
        if (!ficha.getString("sha256").equals(resumo(pacote))) {
            FileUtils.delete(pacote);
            throw new IOException("O Proton baixado não confere com o original e foi apagado. Tente de novo");
        }
        fase = "instalando_proton";
        fracao = 0;
        ContentsManager conteudos = new ContentsManager(contexto);
        String[] falha = {null};
        conteudos.extraContentFile(Uri.fromFile(pacote), new ContentsManager.OnInstallFinishedCallback() {
            @Override
            public void onFailed(ContentsManager.InstallFailedReason motivo, Exception e) {
                falha[0] = String.valueOf(motivo);
            }

            @Override
            public void onSucceed(ContentProfile perfil) {
                conteudos.finishInstallContent(perfil, new ContentsManager.OnInstallFinishedCallback() {
                    @Override
                    public void onFailed(ContentsManager.InstallFailedReason motivo, Exception e) {
                        falha[0] = String.valueOf(motivo);
                    }

                    @Override
                    public void onSucceed(ContentProfile p) {}
                });
            }
        });
        if (falha[0] != null) throw new IOException("O Proton não foi instalado: " + falha[0]);
        FileUtils.delete(pacote);
    }

    /** Continua de onde parou quando o servidor aceita. */
    private static void baixar(String endereco, File destino, long tamanho) throws IOException {
        if (destino.length() > tamanho) FileUtils.delete(destino);
        long ja = destino.length();
        if (ja == tamanho) return;
        HttpURLConnection c = (HttpURLConnection) new URL(endereco).openConnection();
        c.setConnectTimeout(25000);
        c.setReadTimeout(60000);
        if (ja > 0) c.setRequestProperty("Range", "bytes=" + ja + "-");
        try {
            int codigo = c.getResponseCode();
            if (codigo != 200 && codigo != 206) throw new IOException("O servidor do Proton respondeu " + codigo);
            if (codigo == 200) ja = 0;
            try (InputStream e = c.getInputStream(); FileOutputStream s = new FileOutputStream(destino, codigo == 206)) {
                byte[] bloco = new byte[128 * 1024];
                for (int n; (n = e.read(bloco)) > 0; ) {
                    s.write(bloco, 0, n);
                    ja += n;
                    if (ja > tamanho) throw new IOException("O servidor mandou um arquivo diferente do esperado");
                    fracao = (float) ja / tamanho;
                }
            }
        } finally {
            c.disconnect();
        }
        if (ja != tamanho) throw new IOException("A conexão caiu antes do fim. Tente de novo para continuar");
    }

    private static String resumo(File arquivo) throws IOException {
        try (InputStream e = new FileInputStream(arquivo)) {
            MessageDigest conta = MessageDigest.getInstance("SHA-256");
            byte[] bloco = new byte[128 * 1024];
            for (int n; (n = e.read(bloco)) > 0; ) conta.update(bloco, 0, n);
            StringBuilder s = new StringBuilder();
            for (byte b : conta.digest()) s.append(String.format("%02x", b));
            return s.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
    }

    /** Os mesmos valores que a tela "novo ambiente" usa sem ninguém mexer, com o perfil do aparelho. */
    private static void criarAmbiente(Context contexto, String proton) throws IOException, JSONException {
        limparPelaMetade(contexto);
        boolean arm64ec = proton.contains("arm64ec");
        HashMap<String, String> video = GraphicsDriverConfigDialog.parseGraphicsDriverConfig(Container.DEFAULT_GRAPHICSDRIVERCONFIG);
        video.put("version", GPUInformation.isDriverSupported(DefaultVersion.WRAPPER_ADRENO, contexto) ? DefaultVersion.WRAPPER_ADRENO : DefaultVersion.WRAPPER);
        Locale idioma = Locale.getDefault();
        JSONObject d = new JSONObject();
        d.put("name", "X-OS");
        d.put("screenSize", Container.DEFAULT_SCREEN_SIZE);
        d.put("envVars", Container.DEFAULT_ENV_VARS);
        d.put("cpuList", Container.getFallbackCPUList());
        d.put("cpuListWoW64", Container.getFallbackCPUListWoW64());
        d.put("graphicsDriver", Container.DEFAULT_GRAPHICS_DRIVER);
        d.put("graphicsDriverConfig", GraphicsDriverConfigDialog.toGraphicsDriverConfig(video));
        d.put("dxwrapper", Container.DEFAULT_DXWRAPPER);
        d.put("dxwrapperConfig", Container.DEFAULT_DXWRAPPERCONFIG);
        d.put("audioDriver", Container.DEFAULT_AUDIO_DRIVER);
        d.put("emulator", arm64ec ? "fexcore" : "box64");
        d.put("wincomponents", Container.DEFAULT_WINCOMPONENTS);
        d.put("drives", Container.DEFAULT_DRIVES);
        d.put("startupSelection", Container.STARTUP_SELECTION_ESSENTIAL);
        d.put("box64Version", arm64ec ? DefaultVersion.WOWBOX64 : DefaultVersion.BOX64);
        d.put("fexcoreVersion", DefaultVersion.FEXCORE);
        d.put("wineVersion", proton);
        d.put("lc_all", idioma.getLanguage() + '_' + idioma.getCountry() + ".UTF-8");
        ContentsManager conteudos = new ContentsManager(contexto);
        conteudos.syncContents();
        if (new ContainerManager(contexto).criarSemTela(d, conteudos) == null) throw new IOException("O ambiente não foi criado");
    }

    /** Um ambiente sem ficha é sobra de um preparo interrompido, e só ocupa espaço. */
    private static void limparPelaMetade(Context contexto) {
        File[] pastas = new File(ImageFs.find(contexto).getRootDir(), "home").listFiles();
        if (pastas == null) return;
        for (File p : pastas)
            if (p.isDirectory() && p.getName().startsWith(ImageFs.USER + "-") && !new File(p, ".container").exists()) FileUtils.delete(p);
    }
}
