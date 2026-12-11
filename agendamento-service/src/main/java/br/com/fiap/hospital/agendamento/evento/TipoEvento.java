package br.com.fiap.hospital.agendamento.evento;

public enum TipoEvento {
    CONSULTA_AGENDADA("consulta.agendada"),
    CONSULTA_REAGENDADA("consulta.reagendada"),
    CONSULTA_CANCELADA("consulta.cancelada"),
    CONSULTA_REALIZADA("consulta.realizada");

    final String routingKey;
    TipoEvento(String routingKey) { this.routingKey = routingKey; }
}
