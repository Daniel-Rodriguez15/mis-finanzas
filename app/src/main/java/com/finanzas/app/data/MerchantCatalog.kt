package com.finanzas.app.data

/**
 * Un comercio o establecimiento. [icon] es el nombre de un logo de BrandIcons (Simple Icons);
 * si no hay logo se muestra [emoji] (genéricos) o las iniciales sobre [color].
 */
data class Merchant(
    val key: String,
    val name: String,
    val category: String,
    val color: Long,
    val aliases: List<String> = emptyList(),
    val icon: String? = null,
    val emoji: String? = null,
    val generic: Boolean = false,
    val custom: Boolean = false,
)

/** Catálogo de comercios que trae la app (Colombia). Los que crees tú se guardan en la base de datos. */
object MerchantCatalog {
    private fun g(key: String, name: String, emoji: String, category: String) =
        Merchant("g:$key", name, category, 0xFF64748B, emptyList(), emoji = emoji, generic = true)

    private fun b(key: String, name: String, category: String, color: Long, aliases: List<String> = emptyList(), icon: String? = null) =
        Merchant("b:$key", name, category, color, (aliases + name).map { MerchantMatcher.norm(it) }.distinct(), icon = icon)

    /** Genéricos: van de primeras en el buscador, con Tienda a la cabeza. */
    val generics = listOf(
        g("tienda", "Tienda", "🏪", "Mercado"),
        g("supermercado", "Supermercado", "🛒", "Mercado"),
        g("restaurante", "Restaurante", "🍽️", "Comida"),
        g("panaderia", "Panadería", "🥐", "Comida"),
        g("cafeteria", "Cafetería", "☕", "Comida"),
        g("drogueria", "Droguería", "💊", "Salud"),
        g("taxi", "Taxi", "🚕", "Transporte"),
        g("bus", "Bus / transporte público", "🚌", "Transporte"),
        g("gasolina", "Gasolinera", "⛽", "Transporte"),
        g("parqueadero", "Parqueadero", "🅿️", "Transporte"),
        g("ropa", "Almacén de ropa", "👕", "Ropa"),
        g("peluqueria", "Peluquería", "💈", ""),
        g("persona", "Persona", "🙋", "Transferencias"),
        g("otro", "Otro", "📌", ""),
    )

    val brands = listOf(
        // ---- Mercado ----
        b("d1", "D1", "Mercado", 0xFFE30613, listOf("TIENDAS D1", "KOBA")),
        b("ara", "Ara", "Mercado", 0xFFF15A22, listOf("TIENDAS ARA", "JERONIMO MARTINS")),
        b("oxxo", "Oxxo", "Mercado", 0xFFDA291C),
        b("exito", "Éxito", "Mercado", 0xFFFFD100, listOf("ALMACENES EXITO", "EXITO EXPRESS")),
        b("carulla", "Carulla", "Mercado", 0xFF00843D, listOf("CARULLA FRESHMARKET")),
        b("jumbo", "Jumbo", "Mercado", 0xFF00A650, listOf("CENCOSUD")),
        b("olimpica", "Olímpica", "Mercado", 0xFFE4002B, listOf("SAO OLIMPICA", "SUPERTIENDAS OLIMPICA")),
        b("isimo", "Ísimo", "Mercado", 0xFF6CC24A),
        b("surtimax", "Surtimax", "Mercado", 0xFFE30613),
        b("makro", "Makro", "Mercado", 0xFFE30613),
        b("pricesmart", "PriceSmart", "Mercado", 0xFF0055A5),
        b("metro", "Metro", "Mercado", 0xFFF7A600, listOf("SUPERMERCADOS METRO")),
        b("colsubsidio", "Colsubsidio", "Mercado", 0xFF00529B),
        // ---- Comida ----
        b("rappi", "Rappi", "Comida", 0xFFFF441F, listOf("RAPPI COLOMBIA", "RAPPIPAY")),
        b("ubereats", "Uber Eats", "Comida", 0xFF06C167, icon = "ubereats"),
        b("mcdonalds", "McDonald's", "Comida", 0xFFDA291C, listOf("MCDONALDS", "MC DONALDS", "ARCOS DORADOS"), icon = "mcdonalds"),
        b("kfc", "KFC", "Comida", 0xFFF40027, icon = "kfc"),
        b("burgerking", "Burger King", "Comida", 0xFFD62300, icon = "burgerking"),
        b("starbucks", "Starbucks", "Comida", 0xFF006241, icon = "starbucks"),
        b("juanvaldez", "Juan Valdez", "Comida", 0xFF00573F, listOf("JUAN VALDEZ CAFE", "PROCAFECOL")),
        b("frisby", "Frisby", "Comida", 0xFFE30613),
        b("elcorral", "El Corral", "Comida", 0xFFC8102E, listOf("CORRAL")),
        b("crepes", "Crepes & Waffles", "Comida", 0xFF7A1F2B, listOf("CREPES Y WAFFLES", "CREPES AND WAFFLES", "CREPES")),
        b("dominos", "Domino's", "Comida", 0xFF006491, listOf("DOMINOS")),
        b("papajohns", "Papa John's", "Comida", 0xFF00704A, listOf("PAPA JOHNS")),
        b("subway", "Subway", "Comida", 0xFF008C15),
        b("kokoriko", "Kokoriko", "Comida", 0xFFF7A600),
        b("presto", "Presto", "Comida", 0xFFE30613),
        b("dunkin", "Dunkin'", "Comida", 0xFFFF671F, listOf("DUNKIN DONUTS", "DUNKIN")),
        b("tostao", "Tostao'", "Comida", 0xFF231F20, listOf("TOSTAO")),
        // ---- Transporte ----
        b("uber", "Uber", "Transporte", 0xFF000000, listOf("UBER TRIP", "UBER BV", "UBR"), icon = "uber"),
        b("didi", "DiDi", "Transporte", 0xFFFC4C02, listOf("DIDI CHUXING", "DIDI MOBILITY", "DIDI RIDES")),
        b("indrive", "InDrive", "Transporte", 0xFF9ACD32, listOf("INDRIVER", "IN DRIVE", "SUOL INNOVATIONS")),
        b("cabify", "Cabify", "Transporte", 0xFF7350FF),
        b("transmilenio", "TransMilenio", "Transporte", 0xFFC8102E, listOf("TULLAVE", "TU LLAVE", "RECAUDO BOGOTA")),
        b("metromed", "Metro de Medellín", "Transporte", 0xFF0062A8, listOf("CIVICA", "METRO DE MEDELLIN")),
        b("terpel", "Terpel", "Transporte", 0xFFE30613),
        b("primax", "Primax", "Transporte", 0xFF003DA5),
        b("texaco", "Texaco", "Transporte", 0xFFE30613),
        b("biomax", "Biomax", "Transporte", 0xFF00A650),
        // ---- Ropa ----
        b("mattelsa", "Mattelsa", "Ropa", 0xFF111111),
        b("bershka", "Bershka", "Ropa", 0xFF111111),
        b("zara", "Zara", "Ropa", 0xFF000000, icon = "zara"),
        b("pullbear", "Pull&Bear", "Ropa", 0xFF111111, listOf("PULL AND BEAR", "PULL BEAR")),
        b("stradivarius", "Stradivarius", "Ropa", 0xFF111111),
        b("hm", "H&M", "Ropa", 0xFFE50010, listOf("H M", "HENNES"), icon = "handm"),
        b("koaj", "Koaj", "Ropa", 0xFF111111),
        b("arturocalle", "Arturo Calle", "Ropa", 0xFF1B1B1B),
        b("studiof", "Studio F", "Ropa", 0xFF111111),
        b("tennis", "Tennis", "Ropa", 0xFF111111),
        b("offcorss", "Offcorss", "Ropa", 0xFF0072CE),
        b("velez", "Vélez", "Ropa", 0xFF111111, listOf("CUEROS VELEZ")),
        b("americanino", "Americanino", "Ropa", 0xFF1B365D),
        b("pat", "Pat Primo", "Ropa", 0xFF111111, listOf("PATPRIMO")),
        b("nike", "Nike", "Ropa", 0xFF111111, icon = "nike"),
        b("adidas", "Adidas", "Ropa", 0xFF000000, icon = "adidas"),
        b("totto", "Totto", "Ropa", 0xFFE30613),
        b("gef", "GEF", "Ropa", 0xFF111111),
        // ---- Compras ----
        b("mercadolibre", "Mercado Libre", "Compras", 0xFFFFE600, listOf("MERCADOLIBRE", "MERCADO LIBRE", "MELI")),
        b("mercadopago", "Mercado Pago", "Compras", 0xFF00B1EA, listOf("MERCADOPAGO"), icon = "mercadopago"),
        b("amazon", "Amazon", "Compras", 0xFFFF9900, listOf("AMZN", "AMAZON MKTPL")),
        b("aliexpress", "AliExpress", "Compras", 0xFFFF4747, icon = "aliexpress"),
        b("temu", "Temu", "Compras", 0xFFFB7701),
        b("shein", "Shein", "Compras", 0xFF111111),
        b("falabella", "Falabella", "Compras", 0xFF8DB600, listOf("SACI FALABELLA", "FALABELLA COM")),
        b("alkosto", "Alkosto", "Compras", 0xFF004A97),
        b("ktronix", "Ktronix", "Compras", 0xFFE30613),
        b("homecenter", "Homecenter", "Compras", 0xFFF47920, listOf("SODIMAC")),
        b("dollarcity", "Dollarcity", "Compras", 0xFF00A859, listOf("DOLLAR CITY")),
        b("miniso", "Miniso", "Compras", 0xFFE30613),
        b("panamericana", "Panamericana", "Compras", 0xFFE30613),
        b("paypal", "PayPal", "Compras", 0xFF002991, icon = "paypal"),
        // ---- Entretenimiento ----
        b("spotify", "Spotify", "Entretenimiento", 0xFF1ED760, listOf("SPOTIFY AB", "SPOTIFY P", "SPTFY"), icon = "spotify"),
        b("netflix", "Netflix", "Entretenimiento", 0xFFE50914, listOf("NETFLIX COM"), icon = "netflix"),
        b("youtube", "YouTube Premium", "Entretenimiento", 0xFFFF0000, listOf("YOUTUBE", "YOUTUBEPREMIUM", "GOOGLE YOUTUBE"), icon = "youtube"),
        b("disney", "Disney+", "Entretenimiento", 0xFF113CCF, listOf("DISNEY PLUS", "DISNEYPLUS", "DISNEY")),
        b("hbomax", "Max (HBO)", "Entretenimiento", 0xFF000000, listOf("HBO MAX", "HBOMAX", "HBO"), icon = "hbomax"),
        b("primevideo", "Prime Video", "Entretenimiento", 0xFF00A8E1, listOf("PRIME VIDEO", "AMAZON PRIME", "PRIMEVIDEO")),
        b("paramount", "Paramount+", "Entretenimiento", 0xFF0064FF, listOf("PARAMOUNT PLUS", "PARAMOUNT"), icon = "paramountplus"),
        b("crunchyroll", "Crunchyroll", "Entretenimiento", 0xFFFF5E00, icon = "crunchyroll"),
        b("deezer", "Deezer", "Entretenimiento", 0xFFA238FF, icon = "deezer"),
        b("applemusic", "Apple Music", "Entretenimiento", 0xFFFA243C, icon = "applemusic"),
        b("apple", "Apple", "Entretenimiento", 0xFF000000, listOf("APPLE COM BILL", "APPLE COM", "ITUNES"), icon = "apple"),
        b("googleplay", "Google Play", "Entretenimiento", 0xFF414141, listOf("GOOGLE PLAY", "GOOGLE PLAY STORE"), icon = "googleplay"),
        b("steam", "Steam", "Entretenimiento", 0xFF000000, listOf("STEAMGAMES", "VALVE"), icon = "steam"),
        b("playstation", "PlayStation", "Entretenimiento", 0xFF0070D1, listOf("PLAYSTATION NETWORK", "PSN", "SONY INTERACTIVE"), icon = "playstation"),
        b("xbox", "Xbox", "Entretenimiento", 0xFF107C10, listOf("MICROSOFT XBOX")),
        b("roblox", "Roblox", "Entretenimiento", 0xFF000000, icon = "roblox"),
        b("twitch", "Twitch", "Entretenimiento", 0xFF9146FF, icon = "twitch"),
        b("discord", "Discord", "Entretenimiento", 0xFF5865F2, listOf("DISCORD NITRO"), icon = "discord"),
        b("chatgpt", "ChatGPT", "Entretenimiento", 0xFF10A37F, listOf("OPENAI", "CHATGPT PLUS")),
        b("cinecolombia", "Cine Colombia", "Entretenimiento", 0xFFE30613),
        b("cinemark", "Cinemark", "Entretenimiento", 0xFFE30613),
        b("procinal", "Procinal", "Entretenimiento", 0xFF0033A0),
        // ---- Salud ----
        b("farmatodo", "Farmatodo", "Salud", 0xFF00539B),
        b("cruzverde", "Cruz Verde", "Salud", 0xFF009A44, listOf("CRUZVERDE")),
        b("larebaja", "Drogas La Rebaja", "Salud", 0xFFE30613, listOf("LA REBAJA", "DROGAS LA REBAJA")),
        b("locatel", "Locatel", "Salud", 0xFF00A651),
        b("pasteur", "Farmacia Pasteur", "Salud", 0xFF0072CE, listOf("PASTEUR")),
        // ---- Viajes ----
        b("avianca", "Avianca", "Viajes", 0xFFFF0000, icon = "avianca"),
        b("latam", "LATAM", "Viajes", 0xFF1B0088, listOf("LATAM AIRLINES")),
        b("wingo", "Wingo", "Viajes", 0xFF6C2C91),
        b("airbnb", "Airbnb", "Viajes", 0xFFFF5A5F, icon = "airbnb"),
        b("booking", "Booking.com", "Viajes", 0xFF003A9A, listOf("BOOKING COM", "BOOKING"), icon = "bookingdotcom"),
        b("despegar", "Despegar", "Viajes", 0xFF4D2C91),
        // ---- Educación ----
        b("platzi", "Platzi", "Educación", 0xFF98CA3F, icon = "platzi"),
        b("coursera", "Coursera", "Educación", 0xFF0056D2, icon = "coursera"),
        b("udemy", "Udemy", "Educación", 0xFFA435F0, icon = "udemy"),
        b("duolingo", "Duolingo", "Educación", 0xFF58CC02, icon = "duolingo"),
        // ---- Servicios (sin categoría fija) ----
        b("claro", "Claro", "", 0xFFDA291C, listOf("COMCEL", "CLARO COLOMBIA")),
        b("movistar", "Movistar", "", 0xFF019DF4, listOf("TELEFONICA"), icon = "movistar"),
        b("tigo", "Tigo", "", 0xFF00377B, listOf("UNE EPM TELECOMUNICACIONES", "COLOMBIA MOVIL")),
        b("wom", "WOM", "", 0xFF641F7A),
        b("etb", "ETB", "", 0xFF0093D0),
        b("epm", "EPM", "", 0xFF00843D, listOf("EMPRESAS PUBLICAS DE MEDELLIN")),
        b("enel", "Enel", "", 0xFF0555FA, listOf("CODENSA", "ENEL COLOMBIA")),
        b("vanti", "Vanti", "", 0xFF00A3E0, listOf("GAS NATURAL")),
        b("acueducto", "Acueducto", "", 0xFF0072CE, listOf("EAAB", "ACUEDUCTO DE BOGOTA")),
    )

    val all: List<Merchant> = generics + brands
    private val byKey = all.associateBy { it.key }
    fun byKey(key: String?): Merchant? = key?.let(byKey::get)
}

/** Reconoce el comercio en el texto de una notificación. */
object MerchantMatcher {
    fun norm(s: String): String =
        java.text.Normalizer.normalize(s.uppercase(), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace(Regex("[^A-Z0-9]+"), " ")
            .trim()

    private data class Entry(val alias: String, val regex: Regex, val key: String)

    private val builtin: List<Entry> by lazy { entries(MerchantCatalog.brands.flatMap { m -> m.aliases.map { it to m.key } }) }

    private fun entries(pairs: List<Pair<String, String>>) = pairs
        .filter { it.first.length >= 2 }
        .sortedByDescending { it.first.length } // los nombres más largos primero ("UBER EATS" antes que "UBER")
        .map { (a, k) -> Entry(a, Regex("(?<![A-Z0-9])" + Regex.escape(a) + "(?![A-Z0-9])"), k) }

    /**
     * @param learned alias aprendidos (texto normalizado → comercio), tienen prioridad.
     * @param custom comercios creados por ti (se reconocen por su nombre).
     */
    fun match(text: String, learned: Map<String, String> = emptyMap(), custom: List<Merchant> = emptyList()): String? {
        val t = norm(text)
        if (t.isEmpty()) return null
        val extra = entries(learned.toList() + custom.map { norm(it.name) to it.key })
        return (extra + builtin).firstOrNull { it.regex.containsMatchIn(t) }?.key
    }
}
