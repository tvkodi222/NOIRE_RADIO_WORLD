package com.noire.radioworld

private val TR: Map<String, List<String>> = mapOf(
    "ALARM" to listOf("ALARM","ALARM","WECKER","BUDILNIK","RÉVEIL","ALARMA","ALARM","المنبّه","SVEGLIA","БУДИЛЬНИК"),
    "SLEEP" to listOf("SLEEP","SOMNA","SCHLAF","SLEEP","SOMMEIL","DORMIR","UYKU","نوم","SLEEP","СОН"),
    "ISKLJUČI" to listOf("TURN OFF","STÄNG AV","AUSSCHALTEN","ISKLJUČI","ÉTEINDRE","APAGAR","KAPAT","إيقاف","SPEGNI","ВЫКЛЮЧИТЬ"),
    "IZVOZ" to listOf("EXPORT","EXPORTERA","EXPORT","IZVOZ","EXPORTER","EXPORTAR","DIŞA AKTAR","تصدير","ESPORTA","ЭКСПОРТ"),
    "UVOZ" to listOf("IMPORT","IMPORTERA","IMPORT","UVOZ","IMPORTER","IMPORTAR","İÇE AKTAR","استيراد","IMPORTA","ИМПОРТ"),
    "KVALITET" to listOf("QUALITY","KVALITET","QUALITÄT","KVALITET","QUALITÉ","CALIDAD","KALİTE","الجودة","QUALITÀ","КАЧЕСТВО"),
    "OČISTI" to listOf("CLEAR","RENSA","LEEREN","OČISTI","EFFACER","LIMPIAR","TEMİZLE","مسح","CANCELLA","ОЧИСТИТЬ"),
    "PAUSE" to listOf("PAUSE","PAUS","PAUSE","PAUZA","PAUSE","PAUSA","DURAKLAT","إيقاف مؤقت","PAUSA","ПАУЗА"),
    "PLAY" to listOf("PLAY","SPELA","WIEDERGABE","PLAY","LECTURE","REPRODUCIR","OYNAT","تشغيل","RIPRODUCI","ИГРАТЬ"),
    "STOP" to listOf("STOP","STOPP","STOPP","STOP","ARRÊT","DETENER","DURDUR","إيقاف","STOP","СТОП"),
    "SAČUVAJ" to listOf("SAVE","SPARA","SPEICHERN","SAČUVAJ","ENREGISTRER","GUARDAR","KAYDET","حفظ","SALVA","СОХРАНИТЬ"),
    "ZATVORI" to listOf("CLOSE","STÄNG","SCHLIESSEN","ZATVORI","FERMER","CERRAR","KAPAT","إغلاق","CHIUDI","ЗАКРЫТЬ"),
    "NOW PLAYING" to listOf("NOW PLAYING","SPELAS NU","JETZT LÄUFT","NOW PLAYING","EN COURS","SONANDO","ŞİMDİ ÇALIYOR","يُشغَّل الآن","IN RIPRODUZIONE","СЕЙЧАС ИГРАЕТ"),
    "PRONAĐI STANICE" to listOf("FIND STATIONS","HITTA STATIONER","SENDER FINDEN","PRONAĐI STANICE","TROUVER DES STATIONS","BUSCAR EMISORAS","İSTASYON BUL","ابحث عن محطات","TROVA STAZIONI","НАЙТИ СТАНЦИИ"),
    "Nema sačuvanih stanica." to listOf("No saved stations.","Inga sparade stationer.","Keine gespeicherten Sender.","Nema sačuvanih stanica.","Aucune station enregistrée.","No hay emisoras guardadas.","Kayıtlı istasyon yok.","لا توجد محطات محفوظة.","Nessuna stazione salvata.","Нет сохранённых станций."),
    "Radio stream URL" to listOf("Radio stream URL","Radioström-URL","Radio-Stream-URL","Radio stream URL","URL du flux radio","URL de la emisora","Radyo yayın URL","رابط البث الإذاعي","URL stream radio","URL радиопотока"),
    "SEARCH STANICA" to listOf("SEARCH STATIONS","SÖK STATIONER","SENDER SUCHEN","SEARCH STANICA","RECHERCHER","BUSCAR EMISORAS","İSTASYON ARA","ابحث عن محطة","CERCA STAZIONI","ПОИСК СТАНЦИЙ"),
    "TRAŽI" to listOf("SEARCH","SÖK","SUCHEN","TRAŽI","CHERCHER","BUSCAR","ARA","بحث","CERCA","ИСКАТЬ"),
    "TRAŽIM..." to listOf("SEARCHING...","SÖKER...","SUCHE...","TRAŽIM...","RECHERCHE...","BUSCANDO...","ARANIYOR...","جارٍ البحث...","RICERCA...","ПОИСК..."),
    "MOJE STANICE" to listOf("MY STATIONS","MINA STATIONER","MEINE SENDER","MOJE STANICE","MES STATIONS","MIS EMISORAS","İSTASYONLARIM","محطاتي","LE MIE STAZIONI","МОИ СТАНЦИИ"),
    "REC" to listOf("REC","REC","AUFN.","SNIMI","ENR.","GRAB.","KAYIT","تسجيل","REG","ЗАП."),
    "EXPLORE THE WORLD GLOBE" to listOf("EXPLORE THE WORLD GLOBE","UTFORSKA VÄRLDSGLOBEN","WELTKUGEL ERKUNDEN","ISTRAŽI SVETSKI GLOBUS","EXPLORER LE GLOBE","EXPLORAR EL GLOBO","DÜNYA GLOBUNU KEŞFET","استكشف الكرة الأرضية","ESPLORA IL GLOBO","ИССЛЕДУЙ ГЛОБУС")
)

fun tr(s: String): String = TR[s]?.getOrNull(ThemeStore.lang) ?: s
