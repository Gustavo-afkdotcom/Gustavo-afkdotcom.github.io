/* Con * al inicio: también sirve con niños. Las nuevas van al final */
App.D.cuantas=`*Animales de finca
*Frutas
*Cosas de color rojo
*Cosas que hay en una cocina
*Sabores de helado
*Animales que viven en el agua
*Cosas que se llevan a la playa
*Partes del cuerpo
*Cosas que vuelan
*Juguetes
*Cosas redondas
*Personajes de dibujos animados
*Cosas que hay en un salón de clase
*Prendas de ropa
*Medios de transporte
*Dulces y golosinas
*Cosas que dan miedo
*Animales con cuatro patas
*Cosas que hay en el baño
*Verduras
*Deportes
*Cosas frías
*Instrumentos musicales
*Cosas de Navidad
*Palabras que empiezan por M
*Cosas que se hacen antes de dormir
*Oficios y profesiones
*Cosas verdes
*Cuentos infantiles
*Sonidos de animales
Países de África
Capitales de Europa
Departamentos de Colombia
Ciudades de Colombia que no sean capitales
Barrios de Bogotá
Platos típicos colombianos
Canciones de vallenato
Cantantes colombianos
Marcas de carros
Películas de Disney
Películas de terror
Series de televisión
Telenovelas colombianas
Superhéroes
Equipos de fútbol colombiano
Selecciones que han ganado el Mundial
Jugadores de la selección Colombia, de cualquier época
Excusas para llegar tarde
Cosas que se dicen en un velorio
Cosas que se pierden en la casa
Maneras de decir borracho
Ingredientes de una pizza
Tipos de queso
Cocteles
Marcas de cerveza
Razas de perro
Huesos del cuerpo
Planetas y lunas
Elementos de la tabla periódica
Palabras que terminan en -ción
Palabras con doble L
Nombres de mujer con A al principio
Nombres de hombre con J al principio
Inventos de los últimos 100 años
Escritores latinoamericanos
Pintores famosos
Edificios famosos del mundo
Materiales de construcción
Herramientas
Cosas que hay en una obra
Ríos de Sudamérica
Islas del mundo
Idiomas
Monedas de otros países
Dioses griegos
Cosas que hacen las suegras
Frases de mamá
Refranes
Cosas que se compran por impulso
Aplicaciones del celular
Videojuegos
Juegos de mesa
Bailes
Flores
Cosas que se hacen en un trancón
Motivos para terminar con alguien
Cosas que no se le dicen al jefe
Canciones que se cantan en karaoke
Presidentes de cualquier país
Cosas de los años 90`.split('\n').map(l=>({c:l.replace('*',''),k:l[0]==='*'}));
