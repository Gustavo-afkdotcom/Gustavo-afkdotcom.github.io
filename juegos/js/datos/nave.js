/* Pregunta|respuesta|unidad. Solo datos que no cambian con los años; las nuevas van al final */
App.D.nave=`¿Cuántos huesos tiene un adulto?|206|huesos
¿Cuántas teclas tiene un piano?|88|teclas
¿Cuántas teclas blancas tiene un piano?|52|teclas
¿Cuántas casillas tiene un tablero de ajedrez?|64|casillas
¿Cuántos metros mide el Everest sobre el nivel del mar?|8849|metros
¿A cuántos metros sobre el nivel del mar está la cima de Monserrate?|3152|metros
¿Cuántos kilómetros completos tiene una maratón?|42|kilómetros
¿Cuántos metros mide la torre Eiffel, con antenas?|330|metros
¿A cuántos grados centígrados se funde el hierro?|1538|grados
¿A cuántos kilómetros está la Luna, en promedio?|384400|kilómetros
¿Cuántos kilómetros tiene la vuelta a la Tierra por el ecuador?|40075|kilómetros
¿Cuántos metros por segundo viaja el sonido en el aire a 20 grados?|343|metros por segundo
¿Cuántos kilómetros recorre la luz en un segundo?|299792|kilómetros
¿Cuántos departamentos tiene Colombia?|32|departamentos
¿Cuántas localidades tiene Bogotá?|20|localidades
¿Cuántos países son miembros de la ONU?|193|países
¿Cuántos países africanos hay en la ONU?|54|países
¿Cuántos estados tiene México, contando la capital?|32|estados
¿Cuántas provincias tiene España?|50|provincias
¿Con cuántos países y territorios limita Brasil?|10|vecinos
¿Con cuántos países limita China por tierra?|14|países
¿Cuántas fichas tiene un dominó normal?|28|fichas
¿Cuántos puntos suman todas las fichas de un dominó?|168|puntos
¿Cuántas cartas tiene una baraja de póker, sin comodines?|52|cartas
¿Cuántos dientes tiene un adulto, con las cordales?|32|dientes
¿Cuántos dientes de leche tiene un niño?|20|dientes
¿Cuántos cromosomas tiene una célula humana?|46|cromosomas
¿Cuántas vértebras tiene el cuello de una jirafa?|7|vértebras
¿Cuántos corazones tiene un pulpo?|3|corazones
¿Cuántos ojos tiene una abeja?|5|ojos
¿Cuántos meses dura el embarazo de una elefanta?|22|meses
¿Cuántos huesos tiene una mano, con la muñeca?|27|huesos
¿Cuántos huesos tiene un pie?|26|huesos
¿Cuántas horas tiene una semana?|168|horas
¿Cuántas horas tiene un año de 365 días?|8760|horas
¿Cuántos minutos tiene un día?|1440|minutos
¿Cuántos segundos tiene un día?|86400|segundos
¿Cuántos segundos tiene una semana?|604800|segundos
¿Cuántos cuadritos de color tiene un cubo de Rubik de 3 por 3?|54|cuadritos
¿Cuántos metros mide el Burj Khalifa, el edificio de Dubái?|828|metros
¿Cuántos pisos tiene el Empire State?|102|pisos
¿Cuántos metros de largo tenía el Titanic?|269|metros
¿Cuántos metros tiene el tramo central del puente Golden Gate?|1280|metros
¿A cuántos centímetros del piso está el aro de baloncesto?|305|centímetros
¿Cuántos kilómetros mide la Muralla China con todos sus tramos, según la medición oficial?|21196|kilómetros
¿Cuántos días terrestres dura un año en Marte?|687|días
¿Cuántos años terrestres tarda Neptuno en darle la vuelta al Sol?|165|años
¿Cuántos segundos tarda la luz del Sol en llegar a la Tierra?|499|segundos
¿Cuántos kilómetros de diámetro tiene la Tierra?|12742|kilómetros
¿Cuántos kilómetros de diámetro tiene la Luna?|3474|kilómetros
¿Cuántos grados centígrados hay en la superficie del Sol?|5500|grados
¿Cuántos metros cae el Salto Ángel?|979|metros
¿A cuántos metros sobre el nivel del mar está Bogotá?|2640|metros
¿A cuántos metros sobre el nivel del mar está el lago Titicaca?|3812|metros
¿A cuántos metros sobre el nivel del mar está Machu Picchu?|2430|metros
¿Cuántos capítulos tiene Don Quijote, sumando las dos partes?|126|capítulos
¿Cuántos capítulos tiene Cien años de soledad?|20|capítulos
¿Cuántos Pokémon tenía la primera generación?|151|Pokémon
¿Cuántos capítulos tiene la serie Friends?|236|capítulos
¿Cuántos capítulos tiene Breaking Bad?|62|capítulos
¿Cuántos capítulos tiene Juego de tronos?|73|capítulos
¿Cuántos Óscar ganó la película Titanic?|11|premios
¿Cuántos centímetros de alto mide la Mona Lisa?|77|centímetros
¿Cuántos centímetros mide el David de Miguel Ángel?|517|centímetros
¿Cuántos metros mide la Estatua de la Libertad con su pedestal?|93|metros
¿Cuántos metros mide el Cristo Redentor sin la base?|30|metros
¿Cuántas letras tiene el alfabeto español?|27|letras
¿Cuántas cuerdas tiene un arpa de concierto?|47|cuerdas
¿Cuántos elementos tiene la tabla periódica?|118|elementos
¿Cuál es el número atómico del oro?|79|
¿Cuánto suman todos los números del 1 al 100?|5050|
¿Cuánto suman todos los números de una ruleta?|666|
¿Cuántas intersecciones tiene un tablero de go?|361|intersecciones
¿Cuántas casillas tiene la vuelta del Monopoly?|40|casillas
¿Cuál es el puntaje máximo en una partida de bolos?|300|puntos
¿Cuál es el puntaje máximo con tres dardos?|180|puntos
¿Cuántas puntadas dobles tiene una pelota de béisbol?|108|puntadas
¿Cuántos artículos permanentes tenía la Constitución de Colombia de 1991 al firmarse?|380|artículos
¿Cuántos años duró la guerra de los Cien Años?|116|años
¿Cuántos metros medía la Gran Pirámide recién terminada?|147|metros
¿Cuántos kilómetros cuadrados de tierra tiene Colombia?|1141748|kilómetros cuadrados`.split('\n').map(l=>{const[q,a,u]=l.split('|');return{q,a:+a,u}});
