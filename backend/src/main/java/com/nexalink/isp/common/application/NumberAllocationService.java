package com.nexalink.isp.common.application;

import java.time.Clock;
import java.util.Objects;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NumberAllocationService {
    private final JdbcTemplate jdbcTemplate;
    private final Clock clock;

    public NumberAllocationService(JdbcTemplate jdbcTemplate, Clock clock) {
        this.jdbcTemplate = jdbcTemplate;
        this.clock = clock;
    }

    @Transactional
    public String allocate(String sequenceKey) {
        Objects.requireNonNull(sequenceKey, "sequenceKey");
        var rows = jdbcTemplate.query(
                "SELECT prefix, padding, next_value, reset_policy, last_reset_year "
                        + "FROM number_sequence WHERE sequence_key = ? FOR UPDATE",
                (rs, rowNum) -> new Sequence(rs.getString("prefix"), rs.getInt("padding"),
                        rs.getLong("next_value"), rs.getString("reset_policy"),
                        (Integer) rs.getObject("last_reset_year")),
                sequenceKey);
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("Unknown number sequence: " + sequenceKey);
        }

        Sequence sequence = rows.getFirst();
        int year = clock.instant().atZone(clock.getZone()).getYear();
        long value = sequence.nextValue();
        Integer lastResetYear = sequence.lastResetYear();
        if ("YEARLY".equals(sequence.resetPolicy())
                && !Objects.equals(lastResetYear, year)) {
            value = 1;
            lastResetYear = year;
        }
        if (value < 1 || value == Long.MAX_VALUE) {
            throw new IllegalStateException("Number sequence is outside its supported range");
        }
        jdbcTemplate.update("UPDATE number_sequence SET next_value = ?, last_reset_year = ?, "
                        + "version = version + 1 WHERE sequence_key = ?",
                value + 1, lastResetYear, sequenceKey);
        return sequence.prefix() + String.format("%0" + sequence.padding() + "d", value);
    }

    private record Sequence(String prefix, int padding, long nextValue,
                            String resetPolicy, Integer lastResetYear) { }
}
