# Catálogo comunitario G5

La aplicación lee `catalog.json` desde la rama predeterminada del repositorio. Los cambios se distribuyen al fusionar una solicitud de incorporación de cambios.

Para proponer un perfil, añade un objeto al arreglo `profiles` mediante una solicitud de incorporación de cambios. Usa instrucciones propias o material cuya redistribución esté permitida. Incluye la fuente y revisa que no haya claves ni datos personales.

```json
{
  "format": "orbit-g5-v1",
  "name": "Nombre del perfil",
  "source": "Referencia de origen",
  "instructions": "Instrucciones del perfil"
}
```

El catálogo es de solo lectura desde la aplicación. La importación muestra una vista previa y guarda una copia local para su revisión antes de activarla.
