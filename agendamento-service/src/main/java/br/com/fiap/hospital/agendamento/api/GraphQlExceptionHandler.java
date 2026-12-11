package br.com.fiap.hospital.agendamento.api;

import br.com.fiap.hospital.agendamento.consulta.ErroConsulta;
import graphql.GraphQLError;
import graphql.GraphqlErrorBuilder;
import graphql.schema.DataFetchingEnvironment;
import jakarta.persistence.OptimisticLockException;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.graphql.execution.DataFetcherExceptionResolverAdapter;
import org.springframework.graphql.execution.ErrorType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.validation.BindException;

@Component
class GraphQlExceptionHandler extends DataFetcherExceptionResolverAdapter {
    @Override
    protected GraphQLError resolveToSingleError(Throwable ex, DataFetchingEnvironment env) {
        for (Throwable causa = ex; causa != null; causa = causa.getCause()) {
            if (causa instanceof ErroConsulta erro) return erro(env, erro.tipo(), erro.getMessage());
            if (causa instanceof AccessDeniedException) {
                return erro(env, ErrorType.FORBIDDEN, "Operação não permitida para este usuário");
            }
            if (causa instanceof OptimisticLockException || causa instanceof OptimisticLockingFailureException) {
                return erro(env, ErrorType.BAD_REQUEST, "Conflito de versão: recarregue a consulta");
            }
            if (causa instanceof ConstraintViolationException restricao
                    && "uk_consulta_agenda_medico".equals(restricao.getConstraintName())) {
                return erro(env, ErrorType.BAD_REQUEST, "Conflito de agenda: médico já possui consulta neste horário");
            }
            if (causa instanceof BindException || causa instanceof org.springframework.core.convert.ConversionFailedException) {
                return erro(env, ErrorType.BAD_REQUEST, "Argumento inválido para a operação");
            }
        }
        return null;
    }

    private GraphQLError erro(DataFetchingEnvironment env, ErrorType tipo, String mensagem) {
        return GraphqlErrorBuilder.newError(env).errorType(tipo).message(mensagem).build();
    }
}
