package com.crateo.platform.security.authorization;

import static com.crateo.platform.security.testsupport.SecurityFixtures.expectValidationFailure;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.security.Permission;
import com.crateo.platform.contracts.security.Role;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Tests every cell of the {@code PermissionMatrix} against {@code permission-matrix.csv}, which mirrors the roles and
 * permissions table of PRD §5: a row per permission, a column per role, each cell {@code ALL}, {@code ASSIGNED} or
 * {@code -} for not held.
 */
class PermissionMatrixTest {

    private static final String MATRIX_CSV = "/permission-matrix.csv";
    private static final String SEPARATOR = ",";
    private static final String NOT_HELD = "-";
    private static final int PERMISSION_COLUMN = 0;
    private static final int FIRST_ROLE_COLUMN = 1;

    /**
     * Lists every cell of the expected matrix.
     *
     * @return the role, the permission, and the expected reach or {@code null} when not held
     */
    static Stream<Arguments> cells() {
        List<String[]> rows = csv();
        Role[] roles = roles(rows.getFirst());
        return rows.stream().skip(1).flatMap(row -> IntStream.range(0, roles.length)
                .mapToObj(column -> Arguments.of(roles[column], Permission.valueOf(row[PERMISSION_COLUMN]),
                        reach(row[FIRST_ROLE_COLUMN + column]))));
    }

    /**
     * Verifies each role holds each permission with the reach PRD §5 gives it, or not at all.
     *
     * @param role       the role
     * @param permission the permission
     * @param expected   the expected reach, or {@code null} when not held
     */
    @ParameterizedTest(name = "{0} {1} -> {2}")
    @MethodSource("cells")
    void roleHoldsPermissionAsInPrd(Role role, Permission permission, Reach expected) {
        assertThat(PermissionMatrix.reachOf(role, permission)).isEqualTo(Optional.ofNullable(expected));
    }

    /**
     * Verifies the CSV has a column for every role and a row for every permission, so a new role or permission can't
     * ship without its PRD decision.
     */
    @Test
    void csvCoversEveryRoleAndPermission() {
        List<String[]> rows = csv();

        assertThat(roles(rows.getFirst())).containsExactlyInAnyOrder(Role.values());
        assertThat(rows.stream().skip(1).map(row -> Permission.valueOf(row[PERMISSION_COLUMN])))
                .containsExactlyInAnyOrder(Permission.values());
    }

    /**
     * Verifies null arguments are refused.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void nullArgumentsAreRefused() {
        expectValidationFailure(() -> PermissionMatrix.reachOf(null, Permission.PRODUCT_VIEW));
        expectValidationFailure(() -> PermissionMatrix.reachOf(Role.OWNER, null));
    }

    /**
     * Reads the expected matrix.
     *
     * @return the rows, header first, each split into cells
     */
    private static List<String[]> csv() {
        try (InputStream in = Objects.requireNonNull(PermissionMatrixTest.class.getResourceAsStream(MATRIX_CSV));
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            return reader.lines().map(line -> line.split(SEPARATOR)).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Reads the roles from the header row.
     *
     * @param header the header row
     * @return the roles, in column order
     */
    private static Role[] roles(String[] header) {
        return Arrays.stream(header).skip(FIRST_ROLE_COLUMN).map(Role::valueOf).toArray(Role[]::new);
    }

    /**
     * Reads one cell.
     *
     * @param cell {@code ALL}, {@code ASSIGNED} or {@code -}
     * @return the reach, or {@code null} for {@code -}
     */
    private static Reach reach(String cell) {
        return NOT_HELD.equals(cell) ? null : Reach.valueOf(cell);
    }
}
