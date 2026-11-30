package br.com.mapae.locais.dominio;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.LocalTime;
import org.hibernate.annotations.JdbcType;
import org.hibernate.type.descriptor.jdbc.LocalTimeJdbcType;

/**
 * Uma faixa de funcionamento; `fecha` antes de `abre` quer dizer que passa da meia-noite (AD-046).
 * O horário é de parede, sem fuso: o {@link LocalTimeJdbcType} grava e lê direto, porque o
 * `hibernate.jdbc.time_zone=UTC` deslocaria o LocalTime pelo fuso da JVM.
 */
@Embeddable
public record HorarioFuncionamento(
        @Enumerated(EnumType.STRING) @Column(name = "dia_semana", nullable = false, length = 10) DiaSemana diaSemana,
        @JdbcType(LocalTimeJdbcType.class) @Column(name = "abre", nullable = false) LocalTime abre,
        @JdbcType(LocalTimeJdbcType.class) @Column(name = "fecha", nullable = false) LocalTime fecha) {
}
