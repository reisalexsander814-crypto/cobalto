package xos.nucleo

/**
 * Um arquivo de atualização só vale se todas as chaves da versão instalada também estiverem nele, como chave
 * atual ou como chave anterior declarada. Sem saber quem assinou, a resposta é não.
 */
fun mesmaOrigem(instalada: Set<String>, arquivo: Set<String>): Boolean = instalada.isNotEmpty() && arquivo.containsAll(instalada)
