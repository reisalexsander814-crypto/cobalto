pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "cobalto"

include(":app")
// Lógica pura, sem Android: testada em segundos.
include(":nucleo", ":janelas", ":arquivos")
// Módulos que conversam com o Android.
include(":monitor", ":terminal")
// Código de terceiros, vindo do Termux. Ver terceiros/README.md.
include(":terminal-emulator", ":terminal-view")
project(":terminal-emulator").projectDir = file("terceiros/terminal-emulator")
project(":terminal-view").projectDir = file("terceiros/terminal-view")
