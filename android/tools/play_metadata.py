"""Writes fastlane/metadata/android/<locale>/ for Google Play.

The title and the short description are the App Store name and subtitle
(fastlane/metadata/<locale>/name.txt and subtitle.txt), so both stores say the
same. The full description is below. Run from the repository root:

    python3 android/tools/play_metadata.py
"""
import os

ROOT = os.path.join(os.path.dirname(__file__), "..", "..")
IOS = os.path.join(ROOT, "fastlane", "metadata")
OUT = os.path.join(IOS, "android")

# App Store folder -> Google Play locale.
LOCALES = {
    "ar-SA": "ar", "cs": "cs-CZ", "da": "da-DK", "de-DE": "de-DE", "el": "el-GR", "en-US": "en-US",
    "es-ES": "es-ES", "fi": "fi-FI", "fr-FR": "fr-FR", "he": "iw-IL", "hr": "hr", "hu": "hu-HU",
    "it": "it-IT", "ja": "ja-JP", "nl-NL": "nl-NL", "no": "no-NO", "pl": "pl-PL", "pt-BR": "pt-BR",
    "pt-PT": "pt-PT", "ro": "ro", "ru": "ru-RU", "sk": "sk", "sl-SI": "sl", "sv": "sv-SE", "tr": "tr-TR",
}

FULL = {
"en-US": """Bovary helps you enrich your vocabulary, one word at a time, in about a minute a day.

• A daily feed of words suited to your level, each with its meaning, its pronunciation, an example and its origin.
• Ten topics, from emotions to science and literature.
• Short games that make the words stick.
• Favorites, collections and your own words.
• Reminders at the times you choose, and a Home Screen widget with the word of the day.
• Sign in with Google or Apple to find your progress on all your devices.

The Emotions topic is free. A subscription unlocks the other nine topics, in your feed, your lists and your games. You can cancel anytime in your Google Play settings.""",
"fr-FR": """Bovary t’aide à enrichir ton vocabulaire, un mot à la fois, en une minute par jour environ.

• Chaque jour, des mots adaptés à ton niveau, avec leur sens, leur prononciation, un exemple et leur origine.
• Dix thèmes, des émotions aux sciences en passant par la littérature.
• De petits jeux pour retenir les mots.
• Tes favoris, tes collections et tes propres mots.
• Des rappels aux heures que tu choisis, et un widget d’écran d’accueil avec le mot du jour.
• Connecte-toi avec Google ou Apple pour retrouver ta progression sur tous tes appareils.

Le thème Émotions est gratuit. Un abonnement débloque les neuf autres thèmes, dans ton fil, tes listes et tes jeux. Tu peux l’annuler à tout moment dans les paramètres de Google Play.""",
"de-DE": """Bovary hilft dir, deinen Wortschatz zu erweitern, Wort für Wort, in etwa einer Minute am Tag.

• Jeden Tag Wörter passend zu deinem Niveau, mit Bedeutung, Aussprache, einem Beispiel und ihrer Herkunft.
• Zehn Themen, von Gefühlen über Wissenschaft bis Literatur.
• Kurze Spiele, damit die Wörter hängen bleiben.
• Favoriten, Sammlungen und deine eigenen Wörter.
• Erinnerungen zu den Zeiten, die du wählst, und ein Startbildschirm-Widget mit dem Wort des Tages.
• Melde dich mit Google oder Apple an, um deinen Fortschritt auf all deinen Geräten wiederzufinden.

Das Thema Gefühle ist kostenlos. Ein Abo schaltet die anderen neun Themen frei, in deinem Feed, deinen Listen und deinen Spielen. Du kannst es jederzeit in deinen Google Play-Einstellungen kündigen.""",
"es-ES": """Bovary te ayuda a enriquecer tu vocabulario, palabra a palabra, en un minuto al día más o menos.

• Cada día, palabras adaptadas a tu nivel, con su significado, su pronunciación, un ejemplo y su origen.
• Diez temas, de las emociones a la ciencia y la literatura.
• Juegos cortos para que las palabras se queden.
• Favoritos, colecciones y tus propias palabras.
• Recordatorios a las horas que elijas y un widget de pantalla de inicio con la palabra del día.
• Inicia sesión con Google o Apple para encontrar tu progreso en todos tus dispositivos.

El tema Emociones es gratuito. Una suscripción desbloquea los otros nueve temas, en tu feed, tus listas y tus juegos. Puedes cancelarla cuando quieras en los ajustes de Google Play.""",
"it": """Bovary ti aiuta ad arricchire il tuo lessico, una parola alla volta, in circa un minuto al giorno.

• Ogni giorno parole adatte al tuo livello, con significato, pronuncia, un esempio e la loro origine.
• Dieci temi, dalle emozioni alla scienza e alla letteratura.
• Brevi giochi per fissare le parole.
• Preferiti, raccolte e le tue parole.
• Promemoria agli orari che scegli e un widget della schermata Home con la parola del giorno.
• Accedi con Google o Apple per ritrovare i tuoi progressi su tutti i tuoi dispositivi.

Il tema Emozioni è gratuito. Un abbonamento sblocca gli altri nove temi, nel tuo feed, nelle tue liste e nei tuoi giochi. Puoi annullarlo in qualsiasi momento nelle impostazioni di Google Play.""",
"pt-BR": """O Bovary ajuda você a enriquecer seu vocabulário, uma palavra por vez, em cerca de um minuto por dia.

• Todos os dias, palavras adequadas ao seu nível, com significado, pronúncia, um exemplo e sua origem.
• Dez temas, das emoções à ciência e à literatura.
• Jogos curtos para fixar as palavras.
• Favoritos, coleções e suas próprias palavras.
• Lembretes nos horários que você escolher e um widget da tela inicial com a palavra do dia.
• Entre com o Google ou a Apple para encontrar seu progresso em todos os seus dispositivos.

O tema Emoções é gratuito. Uma assinatura desbloqueia os outros nove temas, no seu feed, nas suas listas e nos seus jogos. Você pode cancelar quando quiser nas configurações do Google Play.""",
"pt-PT": """O Bovary ajuda-te a enriquecer o teu vocabulário, uma palavra de cada vez, em cerca de um minuto por dia.

• Todos os dias, palavras adequadas ao teu nível, com o significado, a pronúncia, um exemplo e a origem.
• Dez temas, das emoções à ciência e à literatura.
• Jogos curtos para fixar as palavras.
• Favoritos, coleções e as tuas próprias palavras.
• Lembretes às horas que escolheres e um widget do ecrã principal com a palavra do dia.
• Inicia sessão com a Google ou a Apple para encontrares o teu progresso em todos os teus dispositivos.

O tema Emoções é gratuito. Uma subscrição desbloqueia os outros nove temas, no teu feed, nas tuas listas e nos teus jogos. Podes cancelá-la quando quiseres nas definições do Google Play.""",
"nl-NL": """Bovary helpt je je woordenschat uit te breiden, woord voor woord, in ongeveer een minuut per dag.

• Elke dag woorden op jouw niveau, met hun betekenis, uitspraak, een voorbeeld en hun herkomst.
• Tien thema’s, van emoties tot wetenschap en literatuur.
• Korte spelletjes zodat de woorden blijven hangen.
• Favorieten, verzamelingen en je eigen woorden.
• Herinneringen op de tijden die jij kiest, en een widget voor je startscherm met het woord van de dag.
• Log in met Google of Apple om je voortgang op al je apparaten terug te vinden.

Het thema Emoties is gratis. Een abonnement ontgrendelt de andere negen thema’s, in je feed, je lijsten en je spelletjes. Je kunt het altijd opzeggen in je Google Play-instellingen.""",
"da": """Bovary hjælper dig med at udvide dit ordforråd, ét ord ad gangen, på cirka et minut om dagen.

• Hver dag ord på dit niveau med betydning, udtale, et eksempel og deres oprindelse.
• Ti emner, fra følelser til videnskab og litteratur.
• Korte spil, der får ordene til at sidde fast.
• Favoritter, samlinger og dine egne ord.
• Påmindelser på de tidspunkter, du vælger, og en widget til hjemmeskærmen med dagens ord.
• Log ind med Google eller Apple for at finde dine fremskridt på alle dine enheder.

Emnet Følelser er gratis. Et abonnement låser de andre ni emner op i dit feed, dine lister og dine spil. Du kan opsige det når som helst i dine Google Play-indstillinger.""",
"no": """Bovary hjelper deg med å utvide ordforrådet ditt, ett ord om gangen, på omtrent ett minutt om dagen.

• Hver dag ord tilpasset nivået ditt, med betydning, uttale, et eksempel og opprinnelse.
• Ti emner, fra følelser til vitenskap og litteratur.
• Korte spill som får ordene til å feste seg.
• Favoritter, samlinger og dine egne ord.
• Påminnelser til tidene du velger, og en modul for startskjermen med dagens ord.
• Logg på med Google eller Apple for å finne fremgangen din på alle enhetene dine.

Emnet Følelser er gratis. Et abonnement låser opp de ni andre emnene i feeden, listene og spillene dine. Du kan avslutte det når som helst i Google Play-innstillingene.""",
"sv": """Bovary hjälper dig att utöka ditt ordförråd, ett ord i taget, på ungefär en minut om dagen.

• Varje dag ord anpassade efter din nivå, med betydelse, uttal, ett exempel och ursprung.
• Tio ämnen, från känslor till vetenskap och litteratur.
• Korta spel som får orden att fastna.
• Favoriter, samlingar och dina egna ord.
• Påminnelser på de tider du väljer och en widget för hemskärmen med dagens ord.
• Logga in med Google eller Apple för att hitta dina framsteg på alla dina enheter.

Ämnet Känslor är gratis. En prenumeration låser upp de andra nio ämnena i ditt flöde, dina listor och dina spel. Du kan avsluta den när som helst i dina Google Play-inställningar.""",
"fi": """Bovary auttaa sinua kartuttamaan sanavarastoasi sana kerrallaan, noin minuutissa päivässä.

• Joka päivä tasollesi sopivia sanoja, joissa on merkitys, ääntäminen, esimerkki ja alkuperä.
• Kymmenen aihetta tunteista tieteeseen ja kirjallisuuteen.
• Lyhyitä pelejä, joiden avulla sanat jäävät mieleen.
• Suosikit, kokoelmat ja omat sanasi.
• Muistutukset valitsemiisi aikoihin ja aloitusnäytön widget, jossa on päivän sana.
• Kirjaudu Googlella tai Applella, niin edistymisesi löytyy kaikilta laitteiltasi.

Tunteet-aihe on ilmainen. Tilaus avaa muut yhdeksän aihetta syötteeseesi, listoihisi ja peleihisi. Voit perua sen milloin tahansa Google Playn asetuksista.""",
"pl": """Bovary pomaga wzbogacać słownictwo, słowo po słowie, w około minutę dziennie.

• Codziennie słowa dopasowane do twojego poziomu, ze znaczeniem, wymową, przykładem i pochodzeniem.
• Dziesięć tematów, od emocji po naukę i literaturę.
• Krótkie gry, dzięki którym słowa zostają w pamięci.
• Ulubione, kolekcje i twoje własne słowa.
• Przypomnienia o wybranych porach i widżet ekranu głównego ze słowem dnia.
• Zaloguj się przez Google lub Apple, aby mieć swoje postępy na wszystkich urządzeniach.

Temat Emocje jest bezpłatny. Subskrypcja odblokowuje pozostałe dziewięć tematów w twoim kanale, listach i grach. Możesz ją anulować w każdej chwili w ustawieniach Google Play.""",
"cs": """Bovary ti pomáhá rozšiřovat slovní zásobu, slovo po slovu, zhruba za minutu denně.

• Každý den slova podle tvé úrovně, s významem, výslovností, příkladem a původem.
• Deset témat, od emocí po vědu a literaturu.
• Krátké hry, díky kterým si slova zapamatuješ.
• Oblíbená slova, sbírky a tvoje vlastní slova.
• Připomínky v časech, které si zvolíš, a widget na plochu se slovem dne.
• Přihlas se přes Google nebo Apple a najdeš svůj pokrok na všech svých zařízeních.

Téma Emoce je zdarma. Předplatné odemkne dalších devět témat ve tvém kanálu, seznamech a hrách. Kdykoli ho můžeš zrušit v nastavení Google Play.""",
"sk": """Bovary ti pomáha rozširovať slovnú zásobu, slovo po slove, približne za minútu denne.

• Každý deň slová podľa tvojej úrovne, s významom, výslovnosťou, príkladom a pôvodom.
• Desať tém, od emócií po vedu a literatúru.
• Krátke hry, vďaka ktorým si slová zapamätáš.
• Obľúbené slová, zbierky a tvoje vlastné slová.
• Pripomienky v časoch, ktoré si zvolíš, a miniaplikácia na plochu so slovom dňa.
• Prihlás sa cez Google alebo Apple a nájdeš svoj pokrok na všetkých svojich zariadeniach.

Téma Emócie je zadarmo. Predplatné odomkne ďalších deväť tém v tvojom kanáli, zoznamoch a hrách. Kedykoľvek ho môžeš zrušiť v nastaveniach Google Play.""",
"sl-SI": """Bovary ti pomaga bogatiti besedišče, besedo za besedo, v približno minuti na dan.

• Vsak dan besede, prilagojene tvoji ravni, s pomenom, izgovorjavo, primerom in izvorom.
• Deset tem, od čustev do znanosti in književnosti.
• Kratke igre, s katerimi si besede zapomniš.
• Priljubljene, zbirke in tvoje lastne besede.
• Opomniki ob urah, ki jih izbereš, in pripomoček za začetni zaslon z besedo dneva.
• Prijavi se z Googlom ali Applom in svoj napredek najdi na vseh svojih napravah.

Tema Čustva je brezplačna. Naročnina odklene preostalih devet tem v tvojem viru, seznamih in igrah. Kadar koli jo lahko prekličeš v nastavitvah Google Play.""",
"hr": """Bovary ti pomaže obogatiti rječnik, riječ po riječ, u otprilike minuti dnevno.

• Svaki dan riječi prilagođene tvojoj razini, sa značenjem, izgovorom, primjerom i podrijetlom.
• Deset tema, od emocija do znanosti i književnosti.
• Kratke igre da ti riječi ostanu u pamćenju.
• Omiljene riječi, zbirke i tvoje vlastite riječi.
• Podsjetnici u vrijeme koje odabereš i widget za početni zaslon s riječju dana.
• Prijavi se Googleom ili Appleom i pronađi svoj napredak na svim svojim uređajima.

Tema Emocije je besplatna. Pretplata otključava ostalih devet tema u tvom feedu, popisima i igrama. Možeš je otkazati bilo kada u postavkama Google Playa.""",
"hu": """A Bovary segít bővíteni a szókincsedet, szóról szóra, nagyjából napi egy percben.

• Minden nap a szintedhez illő szavak jelentéssel, kiejtéssel, példával és eredettel.
• Tíz téma az érzelmektől a tudományon át az irodalomig.
• Rövid játékok, hogy a szavak megragadjanak.
• Kedvencek, gyűjtemények és a saját szavaid.
• Emlékeztetők az általad választott időpontokban, és kezdőképernyő-widget a nap szavával.
• Jelentkezz be Google- vagy Apple-fiókkal, és minden eszközödön megtalálod a haladásodat.

Az Érzelmek téma ingyenes. Az előfizetés feloldja a másik kilenc témát a hírfolyamodban, a listáidban és a játékaidban. Bármikor lemondhatod a Google Play beállításaiban.""",
"ro": """Bovary te ajută să-ți îmbogățești vocabularul, cuvânt cu cuvânt, în aproximativ un minut pe zi.

• În fiecare zi, cuvinte potrivite nivelului tău, cu sensul, pronunția, un exemplu și originea lor.
• Zece teme, de la emoții la știință și literatură.
• Jocuri scurte ca să reții cuvintele.
• Favorite, colecții și propriile tale cuvinte.
• Mementouri la orele pe care le alegi și un widget pentru ecranul de pornire cu cuvântul zilei.
• Conectează-te cu Google sau Apple ca să-ți regăsești progresul pe toate dispozitivele.

Tema Emoții este gratuită. Un abonament deblochează celelalte nouă teme, în feedul, listele și jocurile tale. Îl poți anula oricând din setările Google Play.""",
"el": """Το Bovary σε βοηθά να εμπλουτίσεις το λεξιλόγιό σου, μία λέξη τη φορά, σε περίπου ένα λεπτό τη μέρα.

• Κάθε μέρα λέξεις στο επίπεδό σου, με τη σημασία, την προφορά, ένα παράδειγμα και την προέλευσή τους.
• Δέκα θέματα, από τα συναισθήματα ως την επιστήμη και τη λογοτεχνία.
• Σύντομα παιχνίδια για να μένουν οι λέξεις.
• Αγαπημένα, συλλογές και οι δικές σου λέξεις.
• Υπενθυμίσεις τις ώρες που επιλέγεις και ένα widget για την αρχική οθόνη με τη λέξη της ημέρας.
• Συνδέσου με Google ή Apple για να βρίσκεις την πρόοδό σου σε όλες τις συσκευές σου.

Το θέμα Συναισθήματα είναι δωρεάν. Η συνδρομή ξεκλειδώνει τα άλλα εννέα θέματα, στη ροή, τις λίστες και τα παιχνίδια σου. Μπορείς να την ακυρώσεις οποιαδήποτε στιγμή από τις ρυθμίσεις του Google Play.""",
"ru": """Bovary помогает расширять словарный запас, слово за словом, примерно за минуту в день.

• Каждый день слова под твой уровень — со значением, произношением, примером и происхождением.
• Десять тем: от эмоций до науки и литературы.
• Короткие игры, чтобы слова запоминались.
• Избранное, коллекции и твои собственные слова.
• Напоминания в выбранное тобой время и виджет для главного экрана со словом дня.
• Войди через Google или Apple, чтобы видеть свой прогресс на всех устройствах.

Тема «Эмоции» бесплатна. Подписка открывает остальные девять тем в ленте, списках и играх. Ты можешь отменить её в любой момент в настройках Google Play.""",
"tr": """Bovary, günde yaklaşık bir dakikada, kelime kelime söz varlığını zenginleştirmene yardım eder.

• Her gün seviyene uygun kelimeler; anlamı, telaffuzu, bir örnek ve kökeniyle.
• Duygulardan bilime ve edebiyata on konu.
• Kelimelerin akılda kalması için kısa oyunlar.
• Favoriler, koleksiyonlar ve kendi kelimelerin.
• Seçtiğin saatlerde hatırlatıcılar ve günün kelimesini gösteren bir ana ekran widget'ı.
• İlerlemeni tüm cihazlarında bulmak için Google veya Apple ile giriş yap.

Duygular konusu ücretsizdir. Abonelik diğer dokuz konunun kilidini akışında, listelerinde ve oyunlarında açar. Google Play ayarlarından istediğin zaman iptal edebilirsin.""",
"ja": """Bovaryは、1日およそ1分で、ひとつずつ語彙を増やすお手伝いをします。

• 毎日、あなたのレベルに合った言葉を、意味・発音・例文・語源とともにお届けします。
• 感情から科学、文学まで10のトピック。
• 言葉が定着する短いゲーム。
• お気に入り、コレクション、自分で追加した言葉。
• 選んだ時間に届くリマインダーと、今日の言葉を表示するホーム画面ウィジェット。
• GoogleまたはAppleでログインすると、すべてのデバイスで進み具合を引き継げます。

「感情」のトピックは無料です。サブスクリプションで残り9つのトピックが、フィード・リスト・ゲームで使えるようになります。Google Playの設定からいつでもキャンセルできます。""",
"ar-SA": """يساعدك Bovary على إثراء مفرداتك، كلمة بعد كلمة، في دقيقة تقريبًا كل يوم.

• كل يوم كلمات تناسب مستواك، مع معناها ونطقها ومثال عليها وأصلها.
• عشرة مواضيع، من المشاعر إلى العلوم والأدب.
• ألعاب قصيرة تساعدك على تذكّر الكلمات.
• المفضلة والمجموعات وكلماتك الخاصة.
• تذكيرات في الأوقات التي تختارها، وأداة للشاشة الرئيسية تعرض كلمة اليوم.
• سجّل الدخول عبر Google أو Apple لتجد تقدّمك على جميع أجهزتك.

موضوع المشاعر مجاني. يفتح الاشتراك المواضيع التسعة الأخرى في صفحتك وقوائمك وألعابك. يمكنك الإلغاء في أي وقت من إعدادات Google Play.""",
"he": """Bovary עוזרת להעשיר את אוצר המילים, מילה אחר מילה, בכדקה ביום.

• בכל יום מילים שמתאימות לרמה שלכם, עם המשמעות, ההגייה, דוגמה והמקור שלהן.
• עשרה נושאים, מרגשות ועד מדע וספרות.
• משחקים קצרים שעוזרים למילים להיקלט.
• מועדפים, אוספים והמילים שלכם.
• תזכורות בשעות שתבחרו, ווידג'ט למסך הבית עם מילת היום.
• התחברו עם Google או Apple כדי למצוא את ההתקדמות שלכם בכל המכשירים.

הנושא רגשות חינמי. מינוי פותח את תשעת הנושאים האחרים בפיד, ברשימות ובמשחקים. אפשר לבטל בכל רגע בהגדרות של Google Play.""",
}

def main():
    for ios, play in LOCALES.items():
        title = open(os.path.join(IOS, ios, "name.txt"), encoding="utf-8").read().strip()
        short = open(os.path.join(IOS, ios, "subtitle.txt"), encoding="utf-8").read().strip()
        full = FULL[ios].strip()
        assert len(title) <= 30, (ios, title, len(title))
        assert len(short) <= 80, (ios, short)
        assert len(full) <= 4000, ios
        folder = os.path.join(OUT, play)
        os.makedirs(folder, exist_ok=True)
        for name, text in (("title.txt", title), ("short_description.txt", short), ("full_description.txt", full)):
            with open(os.path.join(folder, name), "w", encoding="utf-8") as f:
                f.write(text + "\n")
    print(len(LOCALES), "locales written to", os.path.normpath(OUT))

if __name__ == "__main__":
    main()
