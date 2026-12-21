package com.example.data.local

import android.content.Context
import com.example.data.model.Article
import com.example.data.model.FeedGroup
import com.example.data.remote.WebDavService
import java.io.File

object DefaultNewsCache {

    val DEFAULT_GROUPS = listOf(
        FeedGroup(id = "titulares", name = "Titulares", syncFileName = "titulares_sync.txt"),
        FeedGroup(id = "general", name = "General", syncFileName = "general_sync.txt"),
        FeedGroup(id = "tecnologia", name = "Tecnología", syncFileName = "tecnologia_sync.txt"),
        FeedGroup(id = "ciencia", name = "Ciencia", syncFileName = "ciencia_sync.txt"),
        FeedGroup(id = "economia", name = "Economía", syncFileName = "economia_sync.txt"),
        FeedGroup(id = "deportes", name = "Deportes", syncFileName = "deportes_sync.txt"),
        FeedGroup(id = "cultura", name = "Cultura", syncFileName = "cultura_sync.txt")
    )

    private val TITULARES_SAMPLE_SYNC = """
"El Gobierno aprueba nuevas medidas para impulsar la innovación tecnológica"⇄"El Consejo de Ministros ha dado luz verde este martes al nuevo paquete de reformas orientado al desarrollo digital, conectividad ultrarrápida y modernización."⇄"https://elpais.com/tecnologia/innovacion-medidas-gobierno"⇄"Fri, 30 Oct 2026 14:30:00 +0100"⇄"https://images.unsplash.com/photo-1504384308090-c894fdcc538d?w=800&q=80"⇄"El País"⇄"https://www.google.com/s2/favicons?domain=elpais.com&sz=128"
"La Agencia Espacial Europea presenta los primeros resultados del telescopio espacial"⇄"Los astrónomos confirman el hallazgo de nuevas galaxias lejanas con un nivel de detalle sin precedentes en la historia de la astrofísica moderna."⇄"https://elmundo.es/ciencia/espacio-telescopio-resultados"⇄"Fri, 30 Oct 2026 14:15:00 +0100"⇄"https://images.unsplash.com/photo-1451187580459-43490279c0fa?w=800&q=80"⇄"El Mundo"⇄"https://www.google.com/s2/favicons?domain=elmundo.es&sz=128"
"La transición energética acelera con un récord histórico de generación solar"⇄"Las energías renovables superan el 60% del mix eléctrico nacional gracias a las condiciones meteorológicas favorables y la nueva capacidad instalada."⇄"https://rtve.es/noticias/energia-solar-record-historico"⇄"Fri, 30 Oct 2026 14:00:00 +0100"⇄"https://images.unsplash.com/photo-1509391365360-2e959784a276?w=800&q=80"⇄"RTVE Noticias"⇄"https://www.google.com/s2/favicons?domain=rtve.es&sz=128"
"Avances médicos en tratamientos personalizados muestran resultados esperanzadores"⇄"Ensayos clínicos de fase tres confirman una eficacia superior en terapias dirigidas contra enfermedades degenerativas y respiratorias."⇄"https://20minutos.es/salud/avances-medicos-personalizados"⇄"Fri, 30 Oct 2026 13:45:00 +0100"⇄"https://images.unsplash.com/photo-1576091160399-112ba8d25d1d?w=800&q=80"⇄"20 Minutos"⇄"https://www.google.com/s2/favicons?domain=20minutos.es&sz=128"
"El transporte ferroviario de alta velocidad bate marcas de viajeros en el último trimestre"⇄"Más de ocho millones de personas eligieron el tren frente a otros medios de transporte durante los últimos meses de acuerdo con los datos de movilidad."⇄"https://abc.es/economia/transporte-ferroviario-viajeros"⇄"Fri, 30 Oct 2026 13:30:00 +0100"⇄"https://images.unsplash.com/photo-1474487548417-781cb71495f3?w=800&q=80"⇄"ABC"⇄"https://www.google.com/s2/favicons?domain=abc.es&sz=128"
"Nuevos hallazgos arqueológicos desvelan cómo era la vida urbana en la época romana"⇄"Un equipo de investigadores documenta calles pavimentadas, mosaicos policromados y un complejo sistema hidráulico intacto."⇄"https://eldiario.es/cultura/arqueologia-hallazgos-romana"⇄"Fri, 30 Oct 2026 13:15:00 +0100"⇄"https://images.unsplash.com/photo-1552832230-c0197dd311b5?w=800&q=80"⇄"elDiario.es"⇄"https://www.google.com/s2/favicons?domain=eldiario.es&sz=128"
"La cumbre sobre biodiversidad concluye con un pacto global para proteger los océanos"⇄"Delegaciones de más de 140 países firman un tratado vinculante para salvaguardar el 30 por ciento de las aguas internacionales antes de 2030."⇄"https://lavanguardia.com/natural/pacto-oceanos-biodiversidad"⇄"Fri, 30 Oct 2026 13:00:00 +0100"⇄"https://images.unsplash.com/photo-1544551763-46a013bb70d5?w=800&q=80"⇄"La Vanguardia"⇄"https://www.google.com/s2/favicons?domain=lavanguardia.com&sz=128"
"Científicos descubren un nuevo material superconductor a temperatura casi ambiental"⇄"El descubrimiento podría transformar la transmisión eléctrica y los sistemas de computación de alto rendimiento en los próximos años."⇄"https://elpais.com/ciencia/superconductor-nuevo-material"⇄"Fri, 30 Oct 2026 12:45:00 +0100"⇄"https://images.unsplash.com/photo-1518770660439-4636190af475?w=800&q=80"⇄"El País"⇄"https://www.google.com/s2/favicons?domain=elpais.com&sz=128"
"Las exportaciones agroalimentarias alcanzan cifras récord en los mercados internacionales"⇄"El aceite de oliva virgen extra, los cítricos y las hortalizas lideran el crecimiento comercial en Europa, Asia y América del Norte."⇄"https://cincodias.elpais.com/agroalimentario-exportaciones-record"⇄"Fri, 30 Oct 2026 12:30:00 +0100"⇄"https://images.unsplash.com/photo-1500937386664-56d1dfef3854?w=800&q=80"⇄"Cinco Días"⇄"https://www.google.com/s2/favicons?domain=elpais.com&sz=128"
"El sector aeroespacial europeo impulsa una nueva generación de satélites climáticos"⇄"La constelación meteorológica de última generación monitorizará vientos, humedad y emisiones con una precisión kilométrica en tiempo real."⇄"https://elmundo.es/ciencia/satelites-climaticos-nueva-generacion"⇄"Fri, 30 Oct 2026 12:15:00 +0100"⇄"https://images.unsplash.com/photo-1446776811953-b23d57bd21aa?w=800&q=80"⇄"El Mundo"⇄"https://www.google.com/s2/favicons?domain=elmundo.es&sz=128"
"La restauración de monumentos históricos incorpora escaneo láser y fotogrametría 3D"⇄"Técnicas digitales punteras permiten reconstruir catedrales y fortalezas medievales con exactitud milimétrica preservando su autenticidad."⇄"https://eldiario.es/cultura/restauracion-monumentos-escaner-3d"⇄"Fri, 30 Oct 2026 12:00:00 +0100"⇄"https://images.unsplash.com/photo-1548625361-195fd43e1d13?w=800&q=80"⇄"elDiario.es"⇄"https://www.google.com/s2/favicons?domain=eldiario.es&sz=128"
"La red de bibliotecas públicas amplía sus préstamos digitales y clubes de lectura"⇄"Más de tres millones de lectores acceden a audiolibros y obras especializadas a través de plataformas móviles y comunitarias."⇄"https://rtve.es/noticias/bibliotecas-digitales-lectura"⇄"Fri, 30 Oct 2026 11:45:00 +0100"⇄"https://images.unsplash.com/photo-1524995997946-a1c2e315a42f?w=800&q=80"⇄"RTVE Noticias"⇄"https://www.google.com/s2/favicons?domain=rtve.es&sz=128"
"Las reservas hídricas mejoran gracias a las últimas precipitaciones otoñales"⇄"Los embalses de las principales cuencas hidrográficas ganan capacidad y aseguran el abastecimiento para los próximos trimestres."⇄"https://abc.es/sociedad/reservas-hidricas-embalses-lluvias"⇄"Fri, 30 Oct 2026 11:30:00 +0100"⇄"https://images.unsplash.com/photo-1500382017468-9049fed747ef?w=800&q=80"⇄"ABC"⇄"https://www.google.com/s2/favicons?domain=abc.es&sz=128"
"La educación técnica y vocacional registra un incremento en matrículas de robótica"⇄"Los centros formativos adaptan sus planes docentes ante la creciente demanda laboral en automatización, mantenimiento y redes."⇄"https://20minutos.es/educacion/formacion-profesional-robotica"⇄"Fri, 30 Oct 2026 11:15:00 +0100"⇄"https://images.unsplash.com/photo-1485827404703-89b55fcc595e?w=800&q=80"⇄"20 Minutos"⇄"https://www.google.com/s2/favicons?domain=20minutos.es&sz=128"
"El sector cinematográfico nacional celebra un año con récords de asistencia en salas"⇄"Las producciones independientes y familiares impulsan la taquilla recuperando los niveles previos a la pandemia."⇄"https://lavanguardia.com/cine/taquilla-cine-espanol-record"⇄"Fri, 30 Oct 2026 11:00:00 +0100"⇄"https://images.unsplash.com/photo-1489599849927-2ee91cede3ba?w=800&q=80"⇄"La Vanguardia"⇄"https://www.google.com/s2/favicons?domain=lavanguardia.com&sz=128"
"Expertos recomiendan pautas sencillas de sueño para mejorar la concentración diaria"⇄"Estudios clínicos confirman que mantener horarios regulares y evitar pantallas una hora antes de dormir eleva el rendimiento cognitivo."⇄"https://elpais.com/salud/pautas-sueno-concentracion-cognitiva"⇄"Fri, 30 Oct 2026 10:45:00 +0100"⇄"https://images.unsplash.com/photo-1511295742362-92c96b124e52?w=800&q=80"⇄"El País"⇄"https://www.google.com/s2/favicons?domain=elpais.com&sz=128"
"Las ciudades promueven corredores verdes urbanos para reducir la huella de calor"⇄"Plantar especies autóctonas y ampliar zonas peatonales arboladas baja las temperaturas locales hasta tres grados en verano."⇄"https://eldiario.es/medioambiente/corredores-verdes-ciudades"⇄"Fri, 30 Oct 2026 10:30:00 +0100"⇄"https://images.unsplash.com/photo-1519331379826-f10be5486c6f?w=800&q=80"⇄"elDiario.es"⇄"https://www.google.com/s2/favicons?domain=eldiario.es&sz=128"
"El senderismo y el turismo rural crecen en los valles del norte peninsular"⇄"Viajeros eligen destinos descongestionados en busca de naturaleza, gastronomía tradicional y hospedajes sostenibles."⇄"https://elmundo.es/viajes/turismo-rural-valles-norte"⇄"Fri, 30 Oct 2026 10:15:00 +0100"⇄"https://images.unsplash.com/photo-1464822759023-fed622ff2c3b?w=800&q=80"⇄"El Mundo"⇄"https://www.google.com/s2/favicons?domain=elmundo.es&sz=128"
"La reforestación comunitaria recupera más de quinientas hectáreas de bosque mediterráneo"⇄"Voluntarios y asociaciones vecinales siembran encinas, quejigos y alcornoques protegidos con técnicas de micorrización."⇄"https://rtve.es/noticias/reforestacion-bosque-mediterraneo"⇄"Fri, 30 Oct 2026 10:00:00 +0100"⇄"https://images.unsplash.com/photo-1448375240586-882707db888b?w=800&q=80"⇄"RTVE Noticias"⇄"https://www.google.com/s2/favicons?domain=rtve.es&sz=128"
"Un certamen internacional premia la arquitectura sostenible con materiales locales"⇄"Viviendas bioclimáticas construidas con madera certificada y tierra comprimida destacan por su balance energético nulo."⇄"https://abc.es/cultura/arquitectura-sostenible-premio-internacional"⇄"Fri, 30 Oct 2026 09:45:00 +0100"⇄"https://images.unsplash.com/photo-1600585154340-be6161a56a0c?w=800&q=80"⇄"ABC"⇄"https://www.google.com/s2/favicons?domain=abc.es&sz=128"
"El ciclismo urbano supera el quince por ciento de los desplazamientos diarios en grandes urbes"⇄"La segregación de carriles bici y los sistemas de bicicletas compartidas aceleran el cambio modal de los ciudadanos."⇄"https://20minutos.es/movilidad/ciclismo-urbano-carriles-bici"⇄"Fri, 30 Oct 2026 09:30:00 +0100"⇄"https://images.unsplash.com/photo-1485965120184-e220f721d03e?w=800&q=80"⇄"20 Minutos"⇄"https://www.google.com/s2/favicons?domain=20minutos.es&sz=128"
"Descubren en los fondos marinos una nueva colonia de corales de profundidad"⇄"Un vehículo no tripulado capta arrecifes vivos a más de ochocientos metros de profundidad en perfecto estado de conservación."⇄"https://lavanguardia.com/ciencia/corales-profundidad-descubrimiento"⇄"Fri, 30 Oct 2026 09:15:00 +0100"⇄"https://images.unsplash.com/photo-1546026423-cc4642628d2b?w=800&q=80"⇄"La Vanguardia"⇄"https://www.google.com/s2/favicons?domain=lavanguardia.com&sz=128"
"La protección del patrimonio gastronómico tradicional se afianza con nuevas denominaciones de origen"⇄"Productores artesanales obtienen sellos de calidad europea que avalan procesos sostenibles y fórmulas centenarias."⇄"https://elpais.com/gastronomia/denominaciones-origen-artesanal"⇄"Fri, 30 Oct 2026 09:00:00 +0100"⇄"https://images.unsplash.com/photo-1498837167922-ddd27525d352?w=800&q=80"⇄"El País"⇄"https://www.google.com/s2/favicons?domain=elpais.com&sz=128"
"La orquesta nacional abre temporada con un homenaje a compositores contemporáneos"⇄"El concierto inaugural agota localidades en el auditorio interpretando piezas inéditas y clásicos del siglo veinte."⇄"https://eldiario.es/cultura/orquesta-nacional-temporada-conciertos"⇄"Fri, 30 Oct 2026 08:45:00 +0100"⇄"https://images.unsplash.com/photo-1511192336575-5a79af67a629?w=800&q=80"⇄"elDiario.es"⇄"https://www.google.com/s2/favicons?domain=eldiario.es&sz=128"
"Los observatorios astronómicos registran una lluvia de meteoros de gran intensidad"⇄"Aficionados y científicos disfrutan de cielos despejados con picos de más de setenta trazas luminosas por hora."⇄"https://elmundo.es/ciencia/lluvia-meteoros-observatorios-cielo"⇄"Fri, 30 Oct 2026 08:30:00 +0100"⇄"https://images.unsplash.com/photo-1506703719100-a0f3a48c0f86?w=800&q=80"⇄"El Mundo"⇄"https://www.google.com/s2/favicons?domain=elmundo.es&sz=128"
    """.trimIndent()

    private val TECNOLOGIA_SAMPLE_SYNC = """
"La inteligencia artificial en dispositivos móviles da un salto hacia el procesamiento local"⇄"Nuevos procesadores neuronales integrados permiten ejecutar modelos avanzados directamente en el teléfono sin consumir datos ni depender de la nube."⇄"https://xataka.com/moviles/ia-procesamiento-local-chips"⇄"Fri, 30 Oct 2026 13:50:00 +0100"⇄"https://images.unsplash.com/photo-1518770660439-4636190af475?w=800&q=80"⇄"Xataka"⇄"https://www.google.com/s2/favicons?domain=xataka.com&sz=128"
"El desarrollo de software abierto experimenta un auge en herramientas de productividad"⇄"Comunidades de código abierto lanzan nuevas alternativas seguras, privadas y descentralizadas para la gestión de proyectos y sincronización de notas."⇄"https://genbeta.com/software/codigo-abierto-productividad-herramientas"⇄"Fri, 30 Oct 2026 12:10:00 +0100"⇄"https://images.unsplash.com/photo-1555066931-4365d14bab8c?w=800&q=80"⇄"Genbeta"⇄"https://www.google.com/s2/favicons?domain=genbeta.com&sz=128"
"Nuevos estándares de compresión de imagen permiten reducir el peso visual un setenta por ciento"⇄"El formato de próxima generación preserva nitidez y color reduciendo drásticamente el consumo de datos y memoria en aplicaciones móviles."⇄"https://xataka.com/tecnologia/compresion-imagen-formato-ligero"⇄"Fri, 30 Oct 2026 11:05:00 +0100"⇄"https://images.unsplash.com/photo-1526374965328-7f61d4dc18c5?w=800&q=80"⇄"Xataka"⇄"https://www.google.com/s2/favicons?domain=xataka.com&sz=128"
    """.trimIndent()

    /**
     * Ensures wdrss_cache directory has initial _sync.txt files so the app NEVER starts blank.
     */
    fun ensureLocalCacheFiles(context: Context) {
        try {
            val cacheDir = File(context.filesDir, "wdrss_cache")
            if (!cacheDir.exists()) cacheDir.mkdirs()

            val titularesFile = File(cacheDir, "titulares_sync.txt")
            if (!titularesFile.exists() || titularesFile.length() == 0L) {
                titularesFile.writeText(TITULARES_SAMPLE_SYNC, Charsets.UTF_8)
            }

            val tecnologiaFile = File(cacheDir, "tecnologia_sync.txt")
            if (!tecnologiaFile.exists() || tecnologiaFile.length() == 0L) {
                tecnologiaFile.writeText(TECNOLOGIA_SAMPLE_SYNC, Charsets.UTF_8)
            }
        } catch (e: Exception) {
            android.util.Log.w("DefaultNewsCache", "Could not initialize starter cache: ${e.message}")
        }
    }
}
