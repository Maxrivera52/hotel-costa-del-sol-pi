package com.utp.hotelcostadelsol.dao;

import com.utp.hotelcostadelsol.config.DatabaseConfig;
import com.utp.hotelcostadelsol.model.dto.UsuarioDTO;
import com.utp.hotelcostadelsol.security.PasswordEncoder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Colision de identificadores en el inicio de sesion: una cuenta antigua cuyo nombre de usuario es
 * igual al correo de otra persona. La consulta devuelve ambas filas y el DAO debe probar la contrasena
 * contra cada una, de modo que ninguna cuenta bloquee ni suplante a la otra.
 */
class UsuarioDAOCredencialesTest {

    private static final String IDENTIFICADOR_COMPARTIDO = "ana@correo.pe";
    private static final String CLAVE_CUENTA_ANTIGUA = "ClaveAntigua#1";
    private static final String CLAVE_DUENA_CORREO = "ClaveDuena#2";

    private static String hashCuentaAntigua;
    private static String hashDuenaCorreo;

    private MockedStatic<DatabaseConfig> databaseConfig;
    private PreparedStatement statement;

    @BeforeAll
    static void calcularHashes() {
        hashCuentaAntigua = PasswordEncoder.hashPassword(CLAVE_CUENTA_ANTIGUA);
        hashDuenaCorreo = PasswordEncoder.hashPassword(CLAVE_DUENA_CORREO);
    }

    @BeforeEach
    void setUp() throws SQLException {
        // La cuenta antigua (id 7) aparece primero: su usuario es el correo de la cuenta 12
        ResultSet filas = resultSetCon(List.of(
                fila(7, "ana@correo.pe", "ana.antigua@correo.pe", "Cuenta Antigua", hashCuentaAntigua),
                fila(12, "ana.torres", "ana@correo.pe", "Ana Torres", hashDuenaCorreo)
        ));
        statement = mock(PreparedStatement.class);
        when(statement.executeQuery()).thenReturn(filas);
        Connection connection = mock(Connection.class);
        when(connection.prepareStatement(anyString())).thenReturn(statement);

        databaseConfig = Mockito.mockStatic(DatabaseConfig.class);
        databaseConfig.when(DatabaseConfig::getConnection).thenReturn(connection);
    }

    @AfterEach
    void tearDown() {
        databaseConfig.close();
    }

    @Test
    @DisplayName("La dueña del correo inicia sesion con su contraseña aunque otra cuenta use ese correo como usuario")
    void shouldAuthenticateEmailOwnerWhenAnotherAccountUsesHerEmailAsUsername() {
        Optional<UsuarioDTO> resultado = new UsuarioDAO().validarCredenciales(IDENTIFICADOR_COMPARTIDO, CLAVE_DUENA_CORREO);

        assertTrue(resultado.isPresent(), "La segunda cuenta coincidente tambien debe evaluarse");
        assertEquals(12, resultado.get().getIdUsuario());
        assertEquals("ana.torres", resultado.get().getUsername());
    }

    @Test
    @DisplayName("La cuenta antigua sigue entrando con su propia contraseña y no con la de la dueña del correo")
    void shouldAuthenticateLegacyAccountOnlyWithItsOwnPassword() {
        Optional<UsuarioDTO> resultado = new UsuarioDAO().validarCredenciales(IDENTIFICADOR_COMPARTIDO, CLAVE_CUENTA_ANTIGUA);

        assertTrue(resultado.isPresent());
        assertEquals(7, resultado.get().getIdUsuario());
    }

    @Test
    @DisplayName("Una contraseña que no pertenece a ninguna de las cuentas coincidentes no autentica")
    void shouldRejectPasswordThatMatchesNoneOfTheCollidingAccounts() {
        Optional<UsuarioDTO> resultado = new UsuarioDAO().validarCredenciales(IDENTIFICADOR_COMPARTIDO, "OtraClave#3");

        assertFalse(resultado.isPresent());
    }

    @Test
    @DisplayName("El identificador se busca tanto en el usuario como en el correo")
    void shouldLookUpIdentifierAsUsernameAndAsEmail() throws SQLException {
        new UsuarioDAO().validarCredenciales("  " + IDENTIFICADOR_COMPARTIDO + " ", CLAVE_DUENA_CORREO);

        ArgumentCaptor<String> valor = ArgumentCaptor.forClass(String.class);
        verify(statement).setString(Mockito.eq(1), valor.capture());
        verify(statement).setString(Mockito.eq(2), valor.capture());
        assertEquals(List.of(IDENTIFICADOR_COMPARTIDO, IDENTIFICADOR_COMPARTIDO), valor.getAllValues());
    }

    private static Map<String, Object> fila(int id, String username, String email, String nombre, String hash) {
        Map<String, Object> fila = new HashMap<>();
        fila.put("id_usuario", id);
        fila.put("id_rol", 3);
        fila.put("rol_codigo", "ROLE_CLIENTE");
        fila.put("rol_nombre", "Cliente Huesped");
        fila.put("username", username);
        fila.put("password_hash", hash);
        fila.put("nombre_completo", nombre);
        fila.put("email", email);
        fila.put("telefono", "987654321");
        fila.put("documento_tipo", "DNI");
        fila.put("documento_numero", "7011223" + (id % 10));
        fila.put("estado", "ACTIVO");
        return fila;
    }

    /** ResultSet simulado que recorre las filas dadas, como lo haria el cursor JDBC real. */
    private static ResultSet resultSetCon(List<Map<String, Object>> filas) throws SQLException {
        ResultSet rs = mock(ResultSet.class);
        int[] cursor = {-1};
        when(rs.next()).thenAnswer(inv -> ++cursor[0] < filas.size());
        when(rs.getString(anyString())).thenAnswer(inv -> (String) filas.get(cursor[0]).get(inv.<String>getArgument(0)));
        when(rs.getInt(anyString())).thenAnswer(inv -> (Integer) filas.get(cursor[0]).get(inv.<String>getArgument(0)));
        return rs;
    }
}
