# ADR-0003: `SessionTokenHolder` en Memoria y Aislamiento de Tokens `DEMO_`

- **Contexto:** La app soporta login real (Cognito PKCE y `/api/auth/login` en Vercel) y modo de demostración offline (`DEMO_*`), mientras el backend Vercel exige JWT válidos con verificación de firma y roles.
- **Decisión:** Almacenar el token activo en `SessionTokenHolder` (`@Volatile accessToken`) sincronizado desde `MainActivity`, y filtrar mediante `bearerOrNull()` para enviar `Authorization: Bearer <jwt>` solo cuando el token no comienza con `DEMO_` (case-insensitive) y tiene 3 segmentos JWT.
- **Consecuencias:** Evita bloquear el hilo de red (`runBlocking`), protege endpoints productivos contra envío de tokens ficticios y redacta la cabecera `Authorization` en `HttpLoggingInterceptor` (`NetworkModule`).
