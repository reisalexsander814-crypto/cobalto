package com.winlator.cmod.core;

import android.os.Build;

import java.io.BufferedReader;
import java.io.FileReader;
import java.util.Locale;

/**
 * Escolhe o ajuste inicial pelo chip e pela memória do celular, não pela marca.
 * É só um ponto de partida: vale para ambientes novos e pode ser mudado na tela.
 * Um perfil só vira "testado" depois de medido no aparelho real.
 */
public final class PerfilDoAparelho {
    public static final String CHIP = chip();
    public static final long MEMORIA_MB = memoriaMb();

    /** Chips simples, com GPU Mali-G52 ou G57 de um ou dois núcleos. */
    public static final boolean SIMPLES = contem(
        "MT6768", "MT6769", "MT6781", "MT6789",  // Helio G81, G85, G96, G99, G100, G200
        "T606", "T612", "T615", "T616", "T7250", "UMS9230");

    private static final boolean POUCA_MEMORIA = MEMORIA_MB < 4500;

    public static final String TELA = POUCA_MEMORIA ? "640x360" : SIMPLES ? "854x480" : "1280x720";
    public static final String QUADROS = POUCA_MEMORIA || SIMPLES ? "30" : "0";
    public static final String MEMORIA_DE_VIDEO = POUCA_MEMORIA ? "512" : SIMPLES ? "1024" : "2048";

    private PerfilDoAparelho() {}

    public static String resumo() {
        return "Chip: " + (CHIP.isEmpty() ? "não informado pelo Android" : CHIP)
            + "\nMemória: " + MEMORIA_MB + " MB"
            + "\nTela inicial: " + TELA
            + "\nLimite: " + ("0".equals(QUADROS) ? "sem limite" : QUADROS + " quadros por segundo")
            + "\nSituação: ponto de partida, ainda não testado neste aparelho.";
    }

    private static boolean contem(String... nomes) {
        for (String nome : nomes) if (CHIP.contains(nome)) return true;
        return false;
    }

    private static String chip() {
        String s = Build.HARDWARE + " " + Build.BOARD;
        if (Build.VERSION.SDK_INT >= 31) s = Build.SOC_MODEL + " " + s;
        return s.toUpperCase(Locale.ROOT).trim();
    }

    private static long memoriaMb() {
        try (BufferedReader r = new BufferedReader(new FileReader("/proc/meminfo"))) {
            String linha = r.readLine();
            return Long.parseLong(linha.replaceAll("[^0-9]", "")) / 1024;
        } catch (Exception e) {
            return 0;
        }
    }
}
