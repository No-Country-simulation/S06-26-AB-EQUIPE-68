package com.bitsystem.bitapp.config;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.TimeZone;
import org.apache.commons.logging.Log;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.boot.logging.DeferredLogFactory;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;

/**
 * Fixa o fuso horário padrão da JVM na subida da aplicação, a partir de {@code app.fuso-horario}
 * (variável {@code APP_FUSO_HORARIO}, padrão {@code America/Sao_Paulo}).
 *
 * <p>A tendência da semana, a data gravada em cada check-in, o cenário de demonstração e o campo
 * {@code timestamp} das respostas usam {@code LocalDate.now()} e {@code LocalDateTime.now()}, que leem
 * o fuso padrão da JVM. Sem fixá-lo, o servidor (em UTC) vira o dia três horas antes de Brasília.
 *
 * <p>Roda como {@link EnvironmentPostProcessor}: depois de o {@code application.properties} ser
 * carregado e antes de o contexto do Spring existir. Por isso o fuso já vale quando o primeiro bean
 * é criado, também nos testes com {@code @SpringBootTest}, que não passam pelo método {@code main}.
 */
public class FusoHorarioPostProcessor implements EnvironmentPostProcessor, Ordered {

    static final String PROPRIEDADE = "app.fuso-horario";
    static final String VARIAVEL = "APP_FUSO_HORARIO";

    private final Log log;

    public FusoHorarioPostProcessor(DeferredLogFactory logFactory) {
        this.log = logFactory.getLog(FusoHorarioPostProcessor.class);
    }

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        ZoneId fuso = validar(environment.getProperty(PROPRIEDADE));
        TimeZone.setDefault(TimeZone.getTimeZone(fuso));
        log.info("Fuso horário da aplicação: " + fuso);
    }

    /**
     * {@code ZoneId.of} recusa o nome desconhecido. {@code TimeZone.getTimeZone(String)} não serve
     * para validar: devolve GMT em silêncio e a aplicação subiria no fuso errado sem avisar.
     */
    static ZoneId validar(String valor) {
        if (valor == null) {
            throw new IllegalStateException(VARIAVEL + " não definida: a propriedade " + PROPRIEDADE
                    + " não foi encontrada na configuração.");
        }
        try {
            return ZoneId.of(valor);
        } catch (DateTimeException erro) {
            throw new IllegalStateException(VARIAVEL + " inválida: '" + valor
                    + "' não é um fuso horário reconhecido. Use um identificador como America/Sao_Paulo ou UTC.", erro);
        }
    }

    /** Depois do carregamento do application.properties, que acontece no início da cadeia. */
    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }
}
