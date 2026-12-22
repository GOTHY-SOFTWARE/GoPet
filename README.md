# GoPet

App Android para dejar mascotas al cuidado de otra persona, sin perderse nada.

- **Quien deja a sus mascotas** arma las tareas de cada día (paseos, comida, remedios) y muestra un QR.
- **Quien las cuida** escanea el QR, ve las tareas y las va tildando. Puede sumar fotos y videos, a
  una tarea o al día.
- Con cada tilde, el dueño recibe un aviso en el momento: con sonido, solo vibración o en silencio.
- **Quien arma la misión puede no ser el dueño** de las mascotas. Con otro QR suma a más personas a una o
  varias misiones, para que solo miren o también modifiquen. A ellas la misión les figura como "Misión de
  Damián": el nombre que le puso quien la creó no lo ve nadie más.
- **Enlace para mirar**: una página web con el progreso del día, sin app ni clave. La ve cualquiera que
  tenga el enlace, y se puede anular.

Se entra con el mail y un código. Tiene modo día y noche, tres tamaños de letra, más contraste,
vibración larga, avisos leídos en voz alta y soporte para TalkBack. Anda desde Android 8.

La API está en PranaAPI, carpeta `gopet/`.

## Compilar

Hacen falta el SDK de Android (plataforma 34 y build-tools) y un JDK. No usa Gradle.

```powershell
.\build-apk.ps1
```

Deja `dist\GoPet.apk`, conectado a `https://api.prana-om.com/gopet`.

Para probar en el emulador contra la API local (`npm run gopet:dev` en PranaAPI):

```powershell
.\build-apk.ps1 -Dev
```

Deja `dist\GoPet-dev.apk`.

### La firma

La primera compilación crea la clave en `signing/`, que no se sube al repo. **Guardá una copia**:
Android solo acepta una actualización si está firmada con la misma clave.

## La web

`web/` se publica sola en https://gopet.gothy.xyz (Vercel) con lo que llega a `main`. Es HTML, CSS y
JavaScript, sin compilar:

- `index.html`: la portada. `/GoPet.apk` baja siempre el APK del último release, así que el archivo del
  release tiene que llamarse `GoPet.apk`.
- `view.html`: el enlace para mirar una misión, en `/v/<código>`.

Si cambia de dominio, hay que actualizar `GOPET_WEB_URL` y los
`origins` de GoPet en PranaAPI.

Para probarla contra la API local:

```powershell
node serve-web.mjs
```

La muestra en `http://localhost:8820`. Para que los enlaces de prueba apunten ahí, levantá la API con
`GOPET_WEB_URL=http://localhost:8820`.

## Código

La app está en `src/com/gothysoftware/gopet`, en Java y sin dependencias, salvo ZXing para leer el QR
(`libs/core-3.5.3.jar`, licencia Apache 2.0).

| Archivo | Qué tiene |
|---|---|
| `MainActivity`, `Screen` | Navegación y base de cada pantalla |
| `Ui`, `Art` | Colores, letra, componentes y dibujos |
| `Entry`, `Home`, `Settings` | Ingreso, inicio y ajustes |
| `Setup` | Armar la misión: mascotas, tareas, QR |
| `Share` | Sumar personas con el QR y enlace para mirar |
| `Join`, `Scanner` | Conectarse con el QR o el código |
| `Day`, `Media`, `Photos` | Las tareas del día, fotos y videos |
| `Live`, `LiveService`, `CatchUpJob`, `Notices` | Avisos en vivo y recuperación si se corta la conexión |
| `Api`, `Prefs` | Conexión con la API y datos guardados |
