package madstodolist.github;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

// Cifra los tokens de GitHub antes de guardarlos en la base de datos, con AES-256-GCM y la clave
// de la variable de entorno APP_CLAVE_CIFRADO (32 bytes en base64: openssl rand -base64 32).
// Cada valor cifrado es base64(vector de inicialización de 12 bytes + texto cifrado + etiqueta).
// Sin clave no está activo, y la sincronización con GitHub no aparece.
@Component
public class CifradoTokens {

    private static final String ALGORITMO = "AES/GCM/NoPadding";
    private static final int BYTES_IV = 12;
    private static final int BITS_ETIQUETA = 128;
    private static final SecureRandom ALEATORIO = new SecureRandom();

    private final SecretKeySpec clave;

    public CifradoTokens(@Value("${app.clave-cifrado:}") String claveBase64) {
        if (claveBase64 == null || claveBase64.isBlank()) {
            this.clave = null;
            return;
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(claveBase64.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("APP_CLAVE_CIFRADO no está en base64 (créala con openssl rand -base64 32)");
        }
        if (bytes.length != 32) {
            throw new IllegalArgumentException("APP_CLAVE_CIFRADO tiene que ser de 32 bytes (openssl rand -base64 32)");
        }
        this.clave = new SecretKeySpec(bytes, "AES");
    }

    public boolean estaActivo() {
        return clave != null;
    }

    public String cifra(String texto) {
        if (texto == null) {
            return null;
        }
        compruebaActivo();
        try {
            byte[] iv = new byte[BYTES_IV];
            ALEATORIO.nextBytes(iv);
            Cipher cipher = Cipher.getInstance(ALGORITMO);
            cipher.init(Cipher.ENCRYPT_MODE, clave, new GCMParameterSpec(BITS_ETIQUETA, iv));
            byte[] cifrado = cipher.doFinal(texto.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(ByteBuffer.allocate(iv.length + cifrado.length)
                    .put(iv).put(cifrado).array());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("No se ha podido cifrar el token", e);
        }
    }

    public String descifra(String cifradoBase64) {
        if (cifradoBase64 == null) {
            return null;
        }
        compruebaActivo();
        try {
            byte[] todo = Base64.getDecoder().decode(cifradoBase64);
            Cipher cipher = Cipher.getInstance(ALGORITMO);
            cipher.init(Cipher.DECRYPT_MODE, clave, new GCMParameterSpec(BITS_ETIQUETA, todo, 0, BYTES_IV));
            byte[] texto = cipher.doFinal(todo, BYTES_IV, todo.length - BYTES_IV);
            return new String(texto, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            // Otra clave, o el valor se ha modificado
            throw new IllegalStateException("No se ha podido descifrar el token", e);
        }
    }

    private void compruebaActivo() {
        if (clave == null) {
            throw new IllegalStateException("Falta APP_CLAVE_CIFRADO");
        }
    }
}
