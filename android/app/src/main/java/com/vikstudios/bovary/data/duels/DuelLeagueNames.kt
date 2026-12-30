package com.vikstudios.bovary.data.duels

import com.vikstudios.bovary.data.AppLanguage

/**
 * The writers who name the leagues, as each language writes them. A league's
 * slug is the key; a language not listed keeps the name the server sends.
 */
object DuelLeagueNames {
    fun name(slug: String, fallback: String, language: AppLanguage): String {
        table[language.code]?.getOrNull(slugs.indexOf(slug))?.let { return it }
        return latin[slug]?.let { it[language.code] ?: it[language.base] } ?: fallback
    }

    private val slugs = listOf(
        "aesop", "homer", "sappho", "virgil", "ovid", "murasaki", "dante", "petrarch", "chaucer", "rabelais",
        "montaigne", "cervantes", "shakespeare", "moliere", "la_fontaine", "goethe", "austen", "pushkin",
        "balzac", "hugo", "andersen", "dickens", "baudelaire", "dostoevsky", "tolstoy", "flaubert", "woolf",
        "borges", "camus", "bovary",
    )

    /** The scripts other than Latin, and the languages that respell every name. */
    private val table = mapOf(
        "bg" to listOf("Езоп", "Омир", "Сафо", "Вергилий", "Овидий", "Мурасаки", "Данте", "Петрарка", "Чосър", "Рабле", "Монтен", "Сервантес", "Шекспир", "Молиер", "Лафонтен", "Гьоте", "Остин", "Пушкин", "Балзак", "Юго", "Андерсен", "Дикенс", "Бодлер", "Достоевски", "Толстой", "Флобер", "Улф", "Борхес", "Камю", "Bovary"),
        "lv" to listOf("Ezops", "Homērs", "Sapfo", "Vergilijs", "Ovidijs", "Murasaki", "Dante", "Petrarka", "Čosers", "Rablē", "Monteņs", "Servantess", "Šekspīrs", "Moljērs", "Lafontēns", "Gēte", "Ostina", "Puškins", "Balzaks", "Igo", "Andersens", "Dikenss", "Bodlērs", "Dostojevskis", "Tolstojs", "Flobērs", "Vulfa", "Borhess", "Kamī", "Bovary"),
        "lt" to listOf("Ezopo", "Homero", "Sapfo", "Vergilijaus", "Ovidijaus", "Murasaki", "Dantės", "Petrarkos", "Čoserio", "Rablė", "Montenio", "Servanteso", "Šekspyro", "Moljero", "Lafonteno", "Gėtės", "Ostin", "Puškino", "Balzako", "Hugo", "Anderseno", "Dikenso", "Bodlero", "Dostojevskio", "Tolstojaus", "Flobero", "Vulf", "Borcheso", "Kamiu", "Bovary"),
        "ru" to listOf("Эзоп", "Гомер", "Сапфо", "Вергилий", "Овидий", "Мурасаки", "Данте", "Петрарка", "Чосер", "Рабле",
               "Монтень", "Сервантес", "Шекспир", "Мольер", "Лафонтен", "Гёте", "Остин", "Пушкин", "Бальзак",
               "Гюго", "Андерсен", "Диккенс", "Бодлер", "Достоевский", "Толстой", "Флобер", "Вулф", "Борхес",
               "Камю", "Bovary"),
        "el" to listOf("Αίσωπος", "Όμηρος", "Σαπφώ", "Βιργίλιος", "Οβίδιος", "Μουρασάκι", "Δάντης", "Πετράρχης",
               "Τσόσερ", "Ραμπελαί", "Μονταίνιος", "Θερβάντες", "Σαίξπηρ", "Μολιέρος", "Λα Φονταίν", "Γκαίτε",
               "Όστεν", "Πούσκιν", "Μπαλζάκ", "Ουγκώ", "Άντερσεν", "Ντίκενς", "Μπωντλαίρ", "Ντοστογιέφσκι",
               "Τολστόι", "Φλωμπέρ", "Γουλφ", "Μπόρχες", "Καμύ", "Bovary"),
        "he" to listOf("איזופוס", "הומרוס", "סאפפו", "ורגיליוס", "אובידיוס", "מורסאקי", "דנטה", "פטרארקה", "צ'וסר",
               "רבלה", "מונטן", "סרוונטס", "שייקספיר", "מולייר", "לה פונטן", "גתה", "אוסטן", "פושקין", "בלזק",
               "הוגו", "אנדרסן", "דיקנס", "בודלר", "דוסטויבסקי", "טולסטוי", "פלובר", "וולף", "בורחס", "קאמי",
               "Bovary"),
        "ar" to listOf("إيسوب", "هوميروس", "سافو", "فرجيل", "أوفيد", "موراساكي", "دانتي", "بترارك", "تشوسر", "رابليه",
               "مونتين", "ثيربانتس", "شكسبير", "موليير", "لافونتين", "غوته", "أوستن", "بوشكين", "بلزاك", "هوغو",
               "أندرسن", "ديكنز", "بودلير", "دوستويفسكي", "تولستوي", "فلوبير", "وولف", "بورخيس", "كامو", "Bovary"),
        "ja" to listOf("イソップ", "ホメロス", "サッポー", "ウェルギリウス", "オウィディウス", "紫式部", "ダンテ", "ペトラルカ",
               "チョーサー", "ラブレー", "モンテーニュ", "セルバンテス", "シェイクスピア", "モリエール", "ラ・フォンテーヌ",
               "ゲーテ", "オースティン", "プーシキン", "バルザック", "ユゴー", "アンデルセン", "ディケンズ", "ボードレール",
               "ドストエフスキー", "トルストイ", "フローベール", "ウルフ", "ボルヘス", "カミュ", "Bovary"),
        "zh-Hans" to listOf("伊索", "荷马", "萨福", "维吉尔", "奥维德", "紫式部", "但丁", "彼特拉克", "乔叟", "拉伯雷",
                    "蒙田", "塞万提斯", "莎士比亚", "莫里哀", "拉封丹", "歌德", "奥斯汀", "普希金", "巴尔扎克", "雨果",
                    "安徒生", "狄更斯", "波德莱尔", "陀思妥耶夫斯基", "托尔斯泰", "福楼拜", "伍尔夫", "博尔赫斯", "加缪",
                    "Bovary"),
        "zh-Hant" to listOf("伊索", "荷馬", "莎芙", "維吉爾", "奧維德", "紫式部", "但丁", "佩脫拉克", "喬叟", "拉伯雷",
                    "蒙田", "塞萬提斯", "莎士比亞", "莫里哀", "拉封丹", "歌德", "奧斯汀", "普希金", "巴爾札克", "雨果",
                    "安徒生", "狄更斯", "波特萊爾", "杜斯妥也夫斯基", "托爾斯泰", "福樓拜", "吳爾芙", "波赫士", "卡繆",
                    "Bovary"),
        "ko" to listOf("이솝", "호메로스", "사포", "베르길리우스", "오비디우스", "무라사키 시키부", "단테", "페트라르카", "초서",
               "라블레", "몽테뉴", "세르반테스", "셰익스피어", "몰리에르", "라퐁텐", "괴테", "오스틴", "푸시킨", "발자크",
               "위고", "안데르센", "디킨스", "보들레르", "도스토옙스키", "톨스토이", "플로베르", "울프", "보르헤스", "카뮈",
               "Bovary"),
    )

    /** The Latin-script languages: only the names that change from one language to another. */
    private val latin = mapOf(
        "aesop" to mapOf("et" to "Aisopos", "fr" to "Ésope", "es" to "Esopo", "de" to "Äsop", "pt-BR" to "Esopo", "pt-PT" to "Esopo",
            "it" to "Esopo", "tr" to "Ezop", "pl" to "Ezop", "ro" to "Esop", "nl" to "Aesopus", "sv" to "Aisopos",
            "hu" to "Aiszóposz", "cs" to "Ezop", "da" to "Æsop", "nb" to "Æsop", "hr" to "Ezop", "sl" to "Ezop",
            "sk" to "Ezop", "fi" to "Aisopos"),
        "homer" to mapOf("et" to "Homeros", "fr" to "Homère", "es" to "Homero", "pt-BR" to "Homero", "pt-PT" to "Homero",
            "it" to "Omero", "tr" to "Homeros", "nl" to "Homerus", "sv" to "Homeros", "hu" to "Homérosz",
            "cs" to "Homér", "sk" to "Homér", "fi" to "Homeros"),
        "sappho" to mapOf("es" to "Safo", "pt-BR" to "Safo", "pt-PT" to "Safo", "it" to "Saffo", "pl" to "Safona",
            "sv" to "Sapfo", "hu" to "Szapphó", "cs" to "Sapfó", "da" to "Sapfo", "nb" to "Sapfo", "hr" to "Sapfo",
            "sl" to "Sapfo", "sk" to "Sapfo", "fi" to "Sapfo"),
        "virgil" to mapOf("et" to "Vergilius", "fr" to "Virgile", "es" to "Virgilio", "de" to "Vergil", "pt-BR" to "Virgílio",
            "pt-PT" to "Virgílio", "it" to "Virgilio", "tr" to "Vergilius", "pl" to "Wergiliusz", "ro" to "Vergiliu",
            "nl" to "Vergilius", "sv" to "Vergilius", "hu" to "Vergilius", "cs" to "Vergilius", "da" to "Vergil",
            "nb" to "Vergil", "hr" to "Vergilije", "sl" to "Vergil", "sk" to "Vergílius", "fi" to "Vergilius"),
        "ovid" to mapOf("et" to "Ovidius", "fr" to "Ovide", "es" to "Ovidio", "pt-BR" to "Ovídio", "pt-PT" to "Ovídio",
            "it" to "Ovidio", "tr" to "Ovidius", "pl" to "Owidiusz", "ro" to "Ovidiu", "nl" to "Ovidius",
            "sv" to "Ovidius", "hu" to "Ovidius", "cs" to "Ovidius", "hr" to "Ovidije", "sk" to "Ovídius",
            "fi" to "Ovidius"),
        "petrarch" to mapOf("et" to "Petrarca", "fr" to "Pétrarque", "es" to "Petrarca", "de" to "Petrarca", "pt-BR" to "Petrarca",
            "pt-PT" to "Petrarca", "it" to "Petrarca", "tr" to "Petrarca", "pl" to "Petrarka", "ro" to "Petrarca",
            "nl" to "Petrarca", "sv" to "Petrarca", "hu" to "Petrarca", "cs" to "Petrarca", "da" to "Petrarca",
            "nb" to "Petrarca", "hr" to "Petrarca", "sl" to "Petrarca", "sk" to "Petrarca", "fi" to "Petrarca"),
        "pushkin" to mapOf("et" to "Puškin", "fr" to "Pouchkine", "de" to "Puschkin", "pt-BR" to "Púchkin", "it" to "Puškin",
            "tr" to "Puşkin", "pl" to "Puszkin", "ro" to "Pușkin", "nl" to "Poesjkin", "sv" to "Pusjkin",
            "hu" to "Puskin", "cs" to "Puškin", "da" to "Pusjkin", "nb" to "Pusjkin", "hr" to "Puškin",
            "sl" to "Puškin", "sk" to "Puškin", "fi" to "Puškin"),
        "dostoevsky" to mapOf("et" to "Dostojevski", "fr" to "Dostoïevski", "es" to "Dostoyevski", "de" to "Dostojewski",
            "pt-BR" to "Dostoiévski", "pt-PT" to "Dostoiévski", "it" to "Dostoevskij", "tr" to "Dostoyevski",
            "pl" to "Dostojewski", "ro" to "Dostoievski", "nl" to "Dostojevski", "sv" to "Dostojevskij",
            "hu" to "Dosztojevszkij", "cs" to "Dostojevskij", "da" to "Dostojevskij", "nb" to "Dostojevskij",
            "hr" to "Dostojevski", "sl" to "Dostojevski", "sk" to "Dostojevskij", "fi" to "Dostojevski"),
        "tolstoy" to mapOf("et" to "Tolstoi", "fr" to "Tolstoï", "es" to "Tolstói", "de" to "Tolstoi", "pt-BR" to "Tolstói",
            "pt-PT" to "Tolstói", "it" to "Tolstoj", "pl" to "Tołstoj", "ro" to "Tolstoi", "nl" to "Tolstoj",
            "sv" to "Tolstoj", "hu" to "Tolsztoj", "cs" to "Tolstoj", "da" to "Tolstoj", "nb" to "Tolstoj",
            "hr" to "Tolstoj", "sl" to "Tolstoj", "sk" to "Tolstoj", "fi" to "Tolstoi"),
    )
}
