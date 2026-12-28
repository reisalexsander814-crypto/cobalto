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
       ('"app_name", "Winlator Mali"\n', '"app_name", "X_os.1"\n'),
       ('versionCode 23', 'versionCode 1'),
       ('versionName "1.2.1 Bionic"', 'versionName "0.1.0"'))
trocar(J / "core/WineUtils.java", ("/com.winlator.cmod/storage", "/io.xos.pc/storage"))

# Perfil inicial pelo aparelho.
shutil.copy(aqui / "PerfilDoAparelho.java", J / "core/PerfilDoAparelho.java")
trocar(J / "container/Container.java",
       ('import com.winlator.cmod.core.KeyValueSet;\n', 'import com.winlator.cmod.core.KeyValueSet;\nimport com.winlator.cmod.core.PerfilDoAparelho;\n'),
       ('DEFAULT_SCREEN_SIZE = "1280x720"', 'DEFAULT_SCREEN_SIZE = PerfilDoAparelho.TELA'),
       (',framerate=0,async=0', ',framerate=" + PerfilDoAparelho.QUADROS + ",async=0'),
       (',videoMemorySize=2048"', ',videoMemorySize=" + PerfilDoAparelho.MEMORIA_DE_VIDEO'))

# O serviço de configurações da comunidade é um servidor particular do autor original.
trocar(J / "core/CommunityConfigManager.java",
       ("https://win-mali-proxy.teja44951.workers.dev/", "https://desligado.invalid/"))
trocar(main / "res/menu/main_menu.xml",
       ('android:title="Community Configs" />', 'android:visible="false"\n                    android:title="Community Configs" />'),
       ('android:title="Emulation"', 'android:title="Emulador"'),
       ('android:title="Tools &amp; Drivers"', 'android:title="Ferramentas"'),
       ('android:title="System"', 'android:title="Sistema"'))
trocar(main / "res/menu/shortcut_popup_menu.xml",
       ('android:id="@+id/shortcut_share_community"', 'android:id="@+id/shortcut_share_community" android:visible="false"'))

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

# Primeiras telas em português.
trocar(J / "contents/WineDownloader.java",
       # O original marcava o aviso como visto antes da resposta. Se a tela fosse recriada, ele sumia para sempre.
       ('        if (sActiveWelcomeDialog != null && sActiveWelcomeDialog.isShowing()) return;',
        '        if (sActiveWelcomeDialog != null && sActiveWelcomeDialog.isShowing() && sActiveWelcomeDialog.getOwnerActivity() == activity) return;'),
       ('        sPromptShownThisSession = true;\n        sp.edit().putBoolean("first_wine_prompt_shown", true).apply();\n\n', ''),
       ('        sActiveWelcomeDialog = builder.create();\n',
        '        sActiveWelcomeDialog = builder.create();\n        sActiveWelcomeDialog.setOwnerActivity(activity);\n'),
       ("""            .setOnDismissListener(dialog -> {
                sActiveWelcomeDialog = null;
            });""", """            .setCancelable(false);"""),
       ("""                sActiveWelcomeDialog = null;
                showDownloadDialog(activity, null);
            })
            .setNeutralButton(""", """                sActiveWelcomeDialog = null;
                sPromptShownThisSession = true;
                showDownloadDialog(activity, null);
            })
            .setNeutralButton("""),
       ("""                sActiveWelcomeDialog = null;
                showDownloadDialog(activity, null);
            })
            .setNegativeButton(""", """                sActiveWelcomeDialog = null;
                sPromptShownThisSession = true;
                showDownloadDialog(activity, null);
            })
            .setNegativeButton("""),
       ("""(dialog, which) -> {
                sActiveWelcomeDialog = null;
            })""", """(dialog, which) -> {
                sActiveWelcomeDialog = null;
                sPromptShownThisSession = true;
            })"""),
       ('"Welcome to Winlator Mali"', '"Bem-vindo ao X_os.1"'),
       ('"No Wine or Proton runtimes are installed yet.\\n\\nTo run Windows games with highest performance, download the official Proton 10 runtime:"',
        '"Falta baixar o Proton, que faz os programas do Windows funcionarem. Use o Wi-Fi.\\n\\n" + com.winlator.cmod.core.PerfilDoAparelho.resumo()'),
       ('"Download " + defaultTitle', '"Baixar"'),
       ('"Choose from Sources"', '"Escolher a versão"'),
       ('"Later"', '"Depois"'),
       ('"Wine & Proton Downloader"', '"Baixar Wine e Proton"'))
trocar(J / "ContainersFragment.java",
       ('"No containers yet\\n\\nTap + above to create one"', '"Nenhum ambiente ainda\\n\\nToque em + para criar o primeiro"'))
trocar(J / "MainActivity.java",
       ('"All Files Access Required"', '"Acesso aos arquivos"'),
       ('"In order to grant access to additional storage devices such as USB storage device, the All Files Access permission must be granted. Press Okay to grant All Files Access in your Android Settings."',
        '"O X-OS PC precisa desta permissão para abrir os programas e jogos que você guardou no celular."'),
       ('"Okay"', '"Permitir"'),
       ('"Later"', '"Depois"'))
s = main / "res/values/strings.xml"
t = s.read_text(encoding="utf-8")
for nome, texto in {
    "shortcuts": "Jogos e atalhos", "containers": "Ambientes Windows", "input_controls": "Controles na tela",
    "installing_system_files": "Preparando o sistema…", "about": "Sobre", "settings": "Configurações",
    "file_manager": "Arquivos", "contents": "Componentes", "manage_graphics_drivers": "Drivers de vídeo",
}.items():
    t, n = re.subn(rf'(<string name="{nome}">)[^<]*(</string>)', rf"\g<1>{texto}\g<2>", t)
    if n != 1:
        sys.exit(f"strings.xml: {nome} apareceu {n} vezes")
s.write_text(t, encoding="utf-8")
print("Adaptação concluída")
