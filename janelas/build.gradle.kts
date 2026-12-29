plugins { alias(libs.plugins.kotlin.multiplatform) }

// Primeiro módulo compartilhado. O Android usa a versão JVM; a versão Linux nativa roda os mesmos
// testes sem Java, para provar que nada aqui depende do Android nem da JVM.
kotlin {
    jvmToolchain(17)
    jvm()
    linuxX64()
    sourceSets { commonTest.dependencies { implementation(kotlin("test")) } }
}
