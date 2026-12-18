# Importar HTML desde GitHub

1. Crea un [fine-grained personal access token](https://github.com/settings/personal-access-tokens/new) para el repositorio que quieres leer. En Repository permissions, habilita Contents: Read-only. No habilites permisos de escritura. [Documentación de GitHub](https://docs.github.com/en/rest/repos/contents#get-repository-content).
2. En Orbitchat, guarda el token en **Llaves → Token de GitHub**. No lo pegues en un chat.
3. En **Code Studio → Mis apps → Importar HTML desde GitHub**, indica propietario/repositorio, la ruta a un único archivo .html y, si quieres, una rama o commit. Sin token se pueden leer archivos públicos.

La importación hace una lectura GET, no escribe ni publica en el repositorio. El token va cifrado por Android Keystore, se excluye de respaldos y solo se usa como credencial de la API fija de GitHub sin redirecciones. El HTML (UTF-8, hasta 512 KiB) se abre en Código, no en vista previa por defecto; si hay una sesión de Orbitchat activa, la importación usa el mismo guardado/sincronización que otras apps de Code Studio, como se indica antes de importar. No importa dependencias o recursos relativos de todo el repositorio.
