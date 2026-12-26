package tech.arthurhenrique.ledger.domain;

public enum EntryType {
    /** Saldo inicial na abertura da conta. */
    OPENING,
    /** Saída de uma transferência (valor negativo). */
    DEBIT,
    /** Entrada de uma transferência (valor positivo). */
    CREDIT
}
