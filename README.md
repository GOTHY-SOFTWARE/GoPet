# GoPet

App Android para dejar mascotas al cuidado de otra persona, sin perderse nada.

- **Quien deja a sus mascotas** arma las tareas de cada día (paseos, comida, remedios) y muestra un QR.
- **Quien las cuida** escanea el QR, ve las tareas y las va tildando. Puede sumar fotos y videos, a
  una tarea o al día.
- Con cada tilde, el dueño recibe un aviso en el momento: con sonido, solo vibración o en silencio.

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

## Código

Todo está en `src/com/gothysoftware/gopet`, en Java y sin dependencias, salvo ZXing para leer el QR
(`libs/core-3.5.3.jar`, licencia Apache 2.0).

| Archivo | Qué tiene |
|---|---|
| `MainActivity`, `Screen` | Navegación y base de cada pantalla |
| `Ui`, `Art` | Colores, letra, componentes y dibujos |
| `Entry`, `Home`, `Settings` | Ingreso, inicio y ajustes |
| `Setup` | Armar la misión: mascotas, tareas, QR |
| `Join`, `Scanner` | Conectarse con el QR o el código |
| `Day`, `Media`, `Photos` | Las tareas del día, fotos y videos |
| `Live`, `LiveService`, `CatchUpJob`, `Notices` | Avisos en vivo y recuperación si se corta la conexión |
| `Api`, `Prefs` | Conexión con la API y datos guardados |
