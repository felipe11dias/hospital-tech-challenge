package br.com.fiap.hospital.agendamento.consulta;

import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Repository;

@Repository
class Cadastros {
    private final JdbcClient db;

    Cadastros(JdbcClient db) {
        this.db = db;
    }

    ConsultaView.Paciente paciente(UUID id) {
        return db.sql("select id, nome, email from paciente where id = ?").param(id)
                .query(ConsultaView.Paciente.class).optional()
                .orElseThrow(() -> ErroConsulta.ausente("Paciente"));
    }

    ConsultaView.Medico medico(UUID id) {
        return db.sql("select id, nome, especialidade from medico where id = ?").param(id)
                .query(ConsultaView.Medico.class).optional()
                .orElseThrow(() -> ErroConsulta.ausente("Médico"));
    }

    UUID usuario(String login) {
        return db.sql("select id from usuario where login = ?").param(login).query(UUID.class)
                .optional().orElseThrow(() -> new AccessDeniedException("Usuário sem cadastro"));
    }

    UUID medicoDoUsuario(String login) {
        return db.sql("select medico_id from usuario where login = ? and medico_id is not null")
                .param(login).query(UUID.class).optional()
                .orElseThrow(() -> new AccessDeniedException("Usuário sem cadastro médico"));
    }

    ConsultaView.Autor autor(UUID id) {
        return db.sql("""
                select u.id as usuario_id, coalesce(m.nome, e.nome) as nome,
                       substring(p.nome from 6) as perfil
                  from usuario u join usuario_perfil up on up.usuario_id = u.id
                  join perfil p on p.id = up.perfil_id
                  left join medico m on m.id = u.medico_id
                  left join enfermeiro e on e.id = u.enfermeiro_id
                 where u.id = ?
                """).param(id).query(ConsultaView.Autor.class).single();
    }
}
