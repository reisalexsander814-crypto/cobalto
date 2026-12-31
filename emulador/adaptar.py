"""Transforma o Winlator Mali no X-OS PC. Uso: python3 -I adaptar.py PASTA_DO_WINLATOR

Cada troca confere quantas vezes o trecho aparece. Se o código de origem mudar, isto para com erro.
"""
import pathlib, re, shutil, sys

aqui = pathlib.Path(__file__).resolve().parent
raiz = pathlib.Path(sys.argv[1])
main = raiz / "app/src/main"
J = main / "java/com/winlator/cmod"


def trocar(arquivo, *pares):
    s = arquivo.read_text(encoding="utf-8")
    for antes, depois in pares:
        n = s.count(antes)
        if n != 1:
            sys.exit(f"{arquivo.name}: esperava 1 vez, achei {n}: {antes[:80]!r}")
        s = s.replace(antes, depois)
    arquivo.write_text(s, encoding="utf-8")


# Identidade. O nome curto importa: os caminhos dos sockets do Linux têm limite de tamanho.
trocar(raiz / "app/build.gradle",
       ('applicationId "com.winlator.mali"', 'applicationId "io.xos.pc"'),
       ('versionCode 23', 'versionCode 3'),
       ('versionName "1.2.1 Bionic"', 'versionName "0.3.0"'))
trocar(J / "core/WineUtils.java", ("/com.winlator.cmod/storage", "/io.xos.pc/storage"))

# Perfil inicial pelo aparelho.
shutil.copy(aqui / "PerfilDoAparelho.java", J / "core/PerfilDoAparelho.java")
trocar(J / "container/Container.java",
       ('import com.winlator.cmod.core.KeyValueSet;\n', 'import com.winlator.cmod.core.KeyValueSet;\nimport com.winlator.cmod.core.PerfilDoAparelho;\n'),
       ('DEFAULT_SCREEN_SIZE = "1280x720"', 'DEFAULT_SCREEN_SIZE = PerfilDoAparelho.TELA'),
       (',framerate=0,async=0', ',framerate=" + PerfilDoAparelho.QUADROS + ",async=0'),
       (',videoMemorySize=2048"', ',videoMemorySize=" + PerfilDoAparelho.MEMORIA_DE_VIDEO'))

# Ícone do X-OS.
res_xos = aqui.parent / "app/src/main/res"
shutil.copy(res_xos / "drawable/ic_frente.xml", main / "res/drawable/xos_frente.xml")
(main / "res/values/xos_cores.xml").write_text(
    '<?xml version="1.0" encoding="utf-8"?>\n<resources><color name="xos_fundo">#141B27</color></resources>\n', encoding="utf-8")
for nome in ("ic_launcher.xml", "ic_launcher_round.xml"):
    (main / "res/mipmap-anydpi-v26" / nome).write_text("""<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/xos_fundo" />
    <foreground android:drawable="@drawable/xos_frente" />
</adaptive-icon>
""", encoding="utf-8")

# As telas e as funções do Winlator ficam como no original: nenhum menu, texto ou botão é mudado aqui.
#
# O motor é uma peça do X-OS: sem ícone próprio, abre por cima dele e volta para ele ao sair.
(J / "xos").mkdir(exist_ok=True)
for f in sorted((aqui / "java").glob("*.java")):
    shutil.copy(f, J / "xos" / f.name)
PERMISSAO = 'android:permission="io.xos.permission.MOTOR"'
trocar(main / "AndroidManifest.xml",
       ("""            <intent-filter>
                <action android:name="android.intent.action.MAIN"/>
                <category android:name="android.intent.category.LAUNCHER"/>
            </intent-filter>
""", ""),
       ("""            android:theme="@style/AppTheme.Dark"
            android:screenOrientation="user"
            android:exported="true\"""", f"""            android:theme="@style/AppTheme.Dark"
            android:screenOrientation="user"
            {PERMISSAO}
            android:exported="true\""""),
       # singleTask criaria outra tarefa, fora do X-OS.
       ("""            android:launchMode="singleTask"
            android:supportsPictureInPicture="true\"""", f"""            {PERMISSAO}
            android:supportsPictureInPicture="true\""""),
       ("        <!-- FileProvider for sharing files -->", f"""        <activity
            android:name="com.winlator.cmod.xos.PrepararActivity"
            android:theme="@android:style/Theme.Translucent.NoTitleBar"
            {PERMISSAO}
            android:exported="true" />
        <service
            android:name="com.winlator.cmod.xos.PreparoServico"
            android:foregroundServiceType="dataSync"
            android:exported="false" />
        <provider
            android:name="com.winlator.cmod.xos.PonteDoXos"
            android:authorities="${{applicationId}}.ponte"
            {PERMISSAO}
            android:exported="true" />

        <!-- FileProvider for sharing files -->"""))
trocar(J / "XServerDisplayActivity.java",
       ("                AppUtils.restartApplication(getApplicationContext());",
        """                finish();
                // Processo novo a cada programa, como no original, mas só depois de a tela sair.
                new Handler(getMainLooper()).postDelayed(() -> Runtime.getRuntime().exit(0), 500);"""))
trocar(J / "XServerDisplayActivity.java",
       ('            execArgs = !execArgs.isEmpty() ? " " + execArgs : "";',
        """            // A janela da Steam é um navegador, e o desenho por placa de vídeo dele costuma ficar preto no Wine.
            String nomeDoPrograma = FileUtils.getBasename(shortcut.path);
            if (execArgs.isEmpty() && (nomeDoPrograma.equalsIgnoreCase("steam") || shortcut.name.equalsIgnoreCase("steam")))
                execArgs = "-cef-disable-gpu -no-cef-sandbox";
            execArgs = !execArgs.isEmpty() ? " " + execArgs : "";"""))
trocar(J / "EmulationService.java",
       ("Intent notificationIntent = new Intent(this, XServerDisplayActivity.class);",
        'Intent notificationIntent = getPackageManager().getLaunchIntentForPackage("io.github.reisalexsander814_crypto.cobalto");\n        if (notificationIntent == null) notificationIntent = new Intent(this, MainActivity.class);'),
       ('"Winlator Emulation"', '"X-OS: programa do Windows aberto"'),
       ('"Emulation is running in the background"', '"Toque para voltar a ele"'),
       ('"Stop Emulation"', '"Encerrar"'))
trocar(J / "container/ContainerManager.java",
       ("    private Container createContainer(JSONObject data, ContentsManager contentsManager) {",
        """    public Container criarSemTela(JSONObject data, ContentsManager contentsManager) {
        return createContainer(data, contentsManager);
    }

    private Container createContainer(JSONObject data, ContentsManager contentsManager) {"""))
trocar(J / "SettingsFragment.java",
       ("public static void resetEmulatorsVersion(AppCompatActivity activity)", "public static void resetEmulatorsVersion(android.content.Context activity)"))
trocar(J / "xenvironment/ImageFsInstaller.java",
       ("installWineFromAssets(final MainActivity activity)", "installWineFromAssets(final Context activity)"),
       ("installDriversFromAssets(final MainActivity activity)", "installDriversFromAssets(final Context activity)"),
       ("    public static boolean installIfNeeded(", """    public interface Progresso { void em(float fracao); }

    /** O mesmo de installFromAssets, para o preparo pedido pelo X-OS. Bloqueia até terminar. */
    public static boolean instalarSemTela(Context contexto, Progresso progresso) {
        if (!isInstalling.compareAndSet(false, true)) return false;
        try {
            ImageFs imageFs = ImageFs.find(contexto);
            File rootDir = imageFs.getRootDir();
            SettingsFragment.resetEmulatorsVersion(contexto);
            clearRootDir(rootDir);
            final long previsto = (long)(FileUtils.getSize(contexto, "imagefs.tzst") * (100.0f / 30));
            AtomicLong soma = new AtomicLong();
            boolean certo = TarCompressorUtils.extract(TarCompressorUtils.Type.ZSTD, contexto, "imagefs.tzst", rootDir, (file, size) -> {
                if (size > 0) progresso.em(Math.min(1f, (float) soma.addAndGet(size) / previsto));
                return file;
            });
            if (!certo) return false;
            installWineFromAssets(contexto);
            installDriversFromAssets(contexto);
            FileUtils.symlink("libSDL2-2.0.so", new File(imageFs.getLibDir(), "libSDL2-2.0.so.0").getAbsolutePath());
            resetContainerImgVersions(contexto);
            // Por último: é a marca de que a base está inteira.
            imageFs.createImgVersionFile(LATEST_VERSION);
            return true;
        } finally {
            isInstalling.set(false);
        }
    }

    public static boolean installIfNeeded("""))
print("Adaptação concluída")
