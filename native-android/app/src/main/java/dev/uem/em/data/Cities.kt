package dev.uem.em.data

/**
 * Towns of every country and territory (common English spellings), for the names of generated amateur clubs:
 * "Busan Falcons", "Harare Wolves". Before 23 Dec 2026 these clubs carried the country code ("AD Vipers", "US Collective").
 * Towns whose names read as ordinary words here (Split, Solo) or belong to a famous club with one of the usual club
 * words (Wellington Phoenix, Columbus Crew) are left out.
 */
object Cities {
    private const val TABLE =
        "US:Austin,Portland,Tucson,Omaha,Raleigh,Boise,Tulsa,El Paso,Fresno,Louisville,Spokane,Wichita,Honolulu,Anchorage;" +
        "CA:Halifax,Regina,Saskatoon,Winnipeg,Quebec,Calgary,Edmonton,Kelowna,Moncton,Thunder Bay;" +
        "MX:Guadalajara,Monterrey,Puebla,Tijuana,Mérida,León,Cancún,Querétaro,Toluca,Veracruz;" +
        "CO:Medellín,Cali,Barranquilla,Cartagena,Bucaramanga,Bogotá,Pereira,Manizales;PE:Lima,Arequipa,Trujillo,Cusco,Chiclayo,Piura;" +
        "VE:Caracas,Maracaibo,Maracay,Barquisimeto,Ciudad Guayana;EC:Quito,Guayaquil,Cuenca,Manta,Loja;GT:Guatemala City,Cobán,Escuintla,Antigua;" +
        "CR:San José,Alajuela,Cartago,Heredia,Limón;DO:Santo Domingo,La Vega,Puerto Plata,La Romana;" +
        "AR:Buenos Aires,Córdoba,Rosario,Mendoza,La Plata,Mar del Plata,Salta,Tucumán;CL:Santiago,Valparaíso,Concepción,Antofagasta,Temuco,Iquique;" +
        "UY:Montevideo,Salto,Paysandú,Rivera;PY:Asunción,Encarnación,Luque,Ciudad del Este;BO:La Paz,Santa Cruz,Cochabamba,Sucre,Oruro;" +
        "BR:Recife,Salvador,Curitiba,Porto Alegre,Belo Horizonte,Manaus,Belém,Goiânia,Florianópolis,Campinas,Natal,Brasília;" +
        "GB:Swansea,Dundee,Norwich,Exeter,Reading,Oxford,Lincoln,Preston,Inverness,Derby,Plymouth,Luton;IE:Cork,Galway,Limerick,Waterford,Dublin;" +
        "FR:Lyon,Marseille,Toulouse,Nantes,Bordeaux,Lille,Rennes,Strasbourg,Nice,Grenoble,Dijon,Reims;" +
        "DE:Stuttgart,Leipzig,Dresden,Bremen,Hanover,Essen,Mannheim,Kiel,Rostock,Freiburg,Kassel,Aachen;AT:Vienna,Graz,Linz,Salzburg,Innsbruck,Klagenfurt;" +
        "CH:Zurich,Geneva,Basel,Bern,Lausanne,Lugano,Lucerne;ES:Seville,Zaragoza,Málaga,Bilbao,Murcia,Granada,Vigo,Gijón,Alicante,Valladolid;" +
        "PT:Porto,Braga,Coimbra,Faro,Aveiro,Évora,Setúbal;IT:Turin,Bologna,Naples,Florence,Genoa,Verona,Bari,Palermo,Trieste,Padua;" +
        "NL:Rotterdam,Utrecht,Eindhoven,Groningen,Breda,Nijmegen,Arnhem,Tilburg;BE:Antwerp,Ghent,Bruges,Liège,Leuven,Namur,Charleroi;" +
        "DK:Aarhus,Odense,Aalborg,Esbjerg,Randers,Kolding;SE:Gothenburg,Malmö,Uppsala,Linköping,Örebro,Västerås,Umeå,Lund;" +
        "NO:Bergen,Trondheim,Stavanger,Tromsø,Drammen,Oslo;FI:Tampere,Turku,Oulu,Espoo,Jyväskylä,Lahti;" +
        "PL:Kraków,Gdańsk,Wrocław,Poznań,Łódź,Katowice,Lublin,Szczecin;CZ:Brno,Ostrava,Plzeň,Olomouc,Liberec,Prague;SK:Bratislava,Košice,Žilina,Nitra,Prešov;" +
        "HU:Budapest,Debrecen,Szeged,Pécs,Győr,Miskolc;RO:Cluj,Timișoara,Iași,Brașov,Constanța,Craiova,Sibiu;BG:Sofia,Plovdiv,Varna,Burgas,Ruse;" +
        "RS:Belgrade,Novi Sad,Niš,Kragujevac,Subotica;HR:Zagreb,Rijeka,Osijek,Zadar,Pula;SI:Ljubljana,Maribor,Celje,Kranj,Koper;" +
        "BA:Sarajevo,Banja Luka,Mostar,Tuzla,Zenica;GR:Athens,Thessaloniki,Patras,Heraklion,Larissa,Volos;LT:Vilnius,Kaunas,Klaipėda,Šiauliai;" +
        "LV:Riga,Daugavpils,Liepāja,Jelgava;EE:Tallinn,Tartu,Narva,Pärnu;RU:Moscow,Kazan,Samara,Perm,Ufa,Omsk,Tomsk,Sochi,Voronezh,Tyumen,Irkutsk;" +
        "UA:Kyiv,Kharkiv,Odesa,Dnipro,Lviv,Zaporizhzhia,Poltava,Vinnytsia,Chernihiv,Rivne;BY:Minsk,Gomel,Brest,Grodno,Vitebsk;" +
        "KZ:Almaty,Astana,Shymkent,Karaganda,Aktobe,Pavlodar;UZ:Tashkent,Samarkand,Bukhara,Namangan,Andijan,Fergana;KG:Bishkek,Osh,Karakol,Naryn;" +
        "GE:Tbilisi,Batumi,Kutaisi,Rustavi,Gori;AM:Yerevan,Gyumri,Vanadzor,Dilijan;AZ:Baku,Sumqayit,Lankaran,Shaki,Quba;" +
        "MN:Ulaanbaatar,Erdenet,Darkhan,Khovd,Choibalsan;TR:Istanbul,Ankara,Izmir,Bursa,Antalya,Adana,Konya,Trabzon,Eskişehir,Gaziantep;" +
        "SA:Riyadh,Jeddah,Dammam,Medina,Taif,Abha,Tabuk,Khobar;AE:Dubai,Abu Dhabi,Sharjah,Ajman,Al Ain,Fujairah;" +
        "EG:Cairo,Alexandria,Giza,Luxor,Aswan,Mansoura,Suez,Tanta;MA:Casablanca,Rabat,Marrakesh,Fez,Tangier,Agadir,Oujda;JO:Amman,Irbid,Zarqa,Aqaba,Madaba;" +
        "KW:Kuwait City,Hawally,Salmiya,Jahra;QA:Doha,Al Rayyan,Al Wakrah,Lusail;TN:Tunis,Sfax,Sousse,Bizerte,Gabès,Kairouan;" +
        "DZ:Algiers,Oran,Constantine,Annaba,Blida,Sétif,Tlemcen;IQ:Baghdad,Basra,Mosul,Erbil,Najaf,Karbala,Kirkuk;" +
        "IR:Tehran,Isfahan,Shiraz,Tabriz,Mashhad,Ahvaz,Qom,Rasht;ZA:Cape Town,Pretoria,Bloemfontein,Soweto,Polokwane,Kimberley,Stellenbosch,Rustenburg;" +
        "NG:Lagos,Abuja,Kano,Ibadan,Enugu,Port Harcourt,Benin City,Jos,Kaduna;KE:Nairobi,Mombasa,Kisumu,Nakuru,Eldoret,Thika;" +
        "GH:Accra,Kumasi,Tamale,Takoradi,Cape Coast,Tema;ET:Addis Ababa,Bahir Dar,Gondar,Mekelle,Hawassa,Adama;SN:Dakar,Thiès,Saint-Louis,Touba,Ziguinchor;" +
        "KR:Busan,Incheon,Ulsan,Jeonju,Jeju,Cheongju,Pohang,Gangneung,Suwon,Cheonan,Gimhae,Mokpo;" +
        "CN:Qingdao,Changsha,Xiamen,Tianjin,Shenyang,Harbin,Kunming,Dalian,Nanjing,Wuxi,Ningbo,Fuzhou,Guiyang,Lanzhou;" +
        "TW:Taichung,Kaohsiung,Hsinchu,Keelung,Hualien,Chiayi,Taitung;HK:Kowloon,Sha Tin,Tsuen Wan,Tuen Mun,Mong Kok,Yuen Long,Wan Chai;MO:Macau,Taipa,Coloane,Cotai;" +
        "JP:Sapporo,Sendai,Kobe,Niigata,Nagano,Kyoto,Okayama,Kumamoto,Kanazawa,Naha,Akita,Shizuoka,Matsuyama,Kagoshima;" +
        "VN:Hanoi,Da Nang,Hai Phong,Hue,Can Tho,Nha Trang,Vinh,Da Lat,Vung Tau;TH:Chiang Mai,Phuket,Khon Kaen,Hat Yai,Pattaya,Korat,Udon Thani,Ayutthaya,Chonburi;" +
        "ID:Surabaya,Bandung,Medan,Semarang,Makassar,Yogyakarta,Malang,Denpasar,Palembang,Balikpapan,Manado,Padang,Pontianak;" +
        "PH:Cebu,Davao,Baguio,Iloilo,Bacolod,Quezon,Zamboanga,Laguna,Batangas,Tacloban;MY:Penang,Johor Bahru,Ipoh,Kuching,Melaka,Kota Kinabalu,Shah Alam,Kuantan,Seremban;" +
        "SG:Jurong,Tampines,Woodlands,Bedok,Punggol,Yishun,Clementi,Toa Payoh,Sengkang;KH:Phnom Penh,Siem Reap,Battambang,Sihanoukville,Kampot;" +
        "MM:Yangon,Mandalay,Naypyidaw,Bago,Taunggyi;LA:Vientiane,Luang Prabang,Pakse,Savannakhet,Thakhek;BN:Bandar,Tutong,Kuala Belait,Seria,Muara;" +
        "IN:Pune,Jaipur,Kochi,Indore,Nagpur,Surat,Guwahati,Bhopal,Mysuru,Nashik,Vadodara,Chandigarh,Lucknow;" +
        "PK:Karachi,Lahore,Islamabad,Faisalabad,Multan,Peshawar,Quetta,Sialkot;BD:Dhaka,Chittagong,Sylhet,Rajshahi,Comilla,Barisal,Mymensingh;" +
        "NP:Kathmandu,Pokhara,Lalitpur,Biratnagar,Butwal,Dharan;LK:Colombo,Kandy,Galle,Jaffna,Negombo,Matara;" +
        "AU:Canberra,Hobart,Cairns,Darwin,Townsville,Ballarat,Launceston,Toowoomba,Mackay,Albury;NZ:Auckland,Dunedin,Tauranga,Napier,Nelson,Rotorua,Invercargill,Whangarei;" +
        "AD:Andorra,Escaldes,Encamp,Ordino,La Massana;AF:Herat,Kandahar,Mazar,Jalalabad,Kunduz;AG:Parham,Codrington,Liberta,English Harbour;" +
        "AI:The Valley,Blowing Point,Sandy Ground,Island Harbour;AL:Tirana,Durrës,Vlorë,Shkodër,Elbasan;AO:Luanda,Huambo,Lobito,Benguela,Lubango;" +
        "AS:Pago Pago,Tafuna,Fagatogo,Leone;AW:Oranjestad,San Nicolas,Noord,Savaneta;AX:Mariehamn,Jomala,Eckerö,Finström;" +
        "BB:Bridgetown,Speightstown,Holetown,Oistins;BF:Ouagadougou,Bobo-Dioulasso,Koudougou,Banfora;BH:Manama,Riffa,Muharraq,Isa Town;" +
        "BI:Bujumbura,Gitega,Ngozi,Rumonge;BJ:Cotonou,Porto-Novo,Parakou,Abomey;BL:Gustavia,Saint-Jean,Flamands,Lorient;BM:Hamilton,Somerset,Flatts,St. George's;" +
        "BQ:Kralendijk,Rincon,The Bottom,Windwardside;BS:Nassau,Freeport,Marsh Harbour,Lucaya;BT:Thimphu,Paro,Phuntsholing,Punakha;" +
        "BW:Gaborone,Francistown,Maun,Kasane;BZ:Belize City,Belmopan,San Ignacio,Dangriga,Corozal;CC:West Island,Home Island,Bantam;" +
        "CD:Kinshasa,Lubumbashi,Goma,Bukavu,Kisangani;CF:Bangui,Berbérati,Bambari,Bouar;CG:Brazzaville,Pointe-Noire,Dolisie,Ouesso;" +
        "CI:Abidjan,Bouaké,Yamoussoukro,San-Pédro,Korhogo;CK:Avarua,Arutanga,Titikaveka,Muri;CM:Yaoundé,Douala,Bafoussam,Garoua,Bamenda;" +
        "CU:Havana,Camagüey,Holguín,Matanzas,Cienfuegos;CV:Praia,Mindelo,Assomada,Espargos;CW:Willemstad,Westpunt,Soto,Barber;CX:Poon Saan,Silver City,Drumsite,Settlement;" +
        "CY:Nicosia,Limassol,Larnaca,Paphos,Ayia Napa;DJ:Djibouti,Tadjoura,Obock,Ali Sabieh;DM:Roseau,Portsmouth,Canefield,Grand Bay;" +
        "EH:Laayoune,Dakhla,Smara,Boujdour;ER:Asmara,Keren,Massawa,Assab;FJ:Suva,Nadi,Lautoka,Labasa;FK:Stanley,Goose Green,Port Howard;" +
        "FM:Palikir,Kolonia,Weno,Tofol;FO:Tórshavn,Klaksvík,Runavík,Tvøroyri;GA:Libreville,Port-Gentil,Franceville,Oyem;GD:Gouyave,Grenville,Sauteurs,Grand Anse;" +
        "GF:Cayenne,Kourou,Saint-Laurent,Matoury;GG:St Peter Port,St Sampson,Cobo,Vazon;GI:Gibraltar,Catalan Bay,Europa Point;GL:Nuuk,Sisimiut,Ilulissat,Qaqortoq;" +
        "GM:Banjul,Serekunda,Brikama,Bakau;GN:Conakry,Kankan,Kindia,Labé,Nzérékoré;GP:Basse-Terre,Les Abymes,Le Gosier,Le Moule;GQ:Malabo,Bata,Ebebiyín,Mongomo;" +
        "GU:Hagåtña,Dededo,Tamuning,Yigo;GW:Bissau,Bafatá,Gabú,Cacheu;GY:Georgetown,Linden,New Amsterdam,Bartica;HN:Tegucigalpa,San Pedro Sula,La Ceiba,Choloma,Comayagua;" +
        "HT:Port-au-Prince,Cap-Haïtien,Jacmel,Les Cayes,Gonaïves;IL:Tel Aviv,Haifa,Beersheba,Netanya,Eilat,Ashdod;IM:Douglas,Ramsey,Peel,Castletown;" +
        "IS:Reykjavík,Akureyri,Kópavogur,Selfoss,Keflavík;JE:St Helier,St Aubin,Gorey,St Brelade;JM:Kingston,Montego Bay,Portmore,Mandeville,Ocho Rios;" +
        "KI:Tarawa,Betio,Bairiki,Kiritimati;KM:Moroni,Mutsamudu,Fomboni,Domoni;KN:Basseterre,Charlestown,Sandy Point,Cayon;KP:Pyongyang,Hamhung,Wonsan,Kaesong,Sinuiju;" +
        "KY:George Town,Bodden Town,West Bay,East End;LB:Beirut,Byblos,Sidon,Zahle,Tyre;LC:Castries,Gros Islet,Vieux Fort,Dennery;LI:Vaduz,Schaan,Triesen,Balzers;" +
        "LR:Monrovia,Gbarnga,Buchanan,Ganta;LS:Maseru,Mafeteng,Leribe,Mokhotlong;LU:Luxembourg,Esch,Differdange,Dudelange,Ettelbruck;LY:Tripoli,Benghazi,Misrata,Sabha,Zawiya;" +
        "MC:Monte Carlo,La Condamine,Fontvieille;MD:Chișinău,Bălți,Cahul,Orhei,Ungheni;ME:Podgorica,Nikšić,Budva,Kotor,Cetinje;MF:Marigot,Grand Case,Orient Bay;" +
        "MG:Antananarivo,Toamasina,Antsirabe,Mahajanga,Toliara;MH:Majuro,Ebeye,Jaluit,Laura;MK:Skopje,Bitola,Ohrid,Kumanovo,Tetovo;ML:Bamako,Sikasso,Ségou,Kayes,Mopti;" +
        "MP:Saipan,Garapan,Tinian,Rota;MQ:Fort-de-France,Le Lamentin,Le Robert,Sainte-Anne;MR:Nouakchott,Nouadhibou,Kaédi,Rosso;MS:Brades,Little Bay,Salem;" +
        "MT:Valletta,Sliema,Birkirkara,Mosta,Gozo;MU:Port Louis,Curepipe,Quatre Bornes,Vacoas;MV:Malé,Hulhumalé,Addu,Fuvahmulah;MW:Lilongwe,Blantyre,Mzuzu,Zomba;" +
        "MZ:Maputo,Beira,Nampula,Matola,Tete;NA:Windhoek,Walvis Bay,Swakopmund,Rundu;NC:Nouméa,Dumbéa,Païta,Bourail;NE:Niamey,Zinder,Maradi,Agadez;" +
        "NF:Burnt Pine,Cascade,Middlegate;NI:Managua,Masaya,Estelí,Matagalpa;NR:Yaren,Denigomodu,Aiwo,Meneng;NU:Alofi,Avatele,Hakupu,Mutalau;" +
        "OM:Muscat,Salalah,Sohar,Nizwa,Sur;PA:Panama City,Colón,Chitré,Boquete;PF:Papeete,Moorea,Bora Bora,Punaauia;PG:Port Moresby,Lae,Madang,Goroka,Kokopo;" +
        "PM:Saint-Pierre,Miquelon,Langlade;PN:Adamstown,Bounty Bay;PR:San Juan,Ponce,Mayagüez,Bayamón,Caguas,Arecibo;PS:Ramallah,Nablus,Hebron,Bethlehem,Jenin;" +
        "PW:Koror,Melekeok,Airai,Peleliu;RE:Saint-Denis,Saint-Paul,Le Tampon,Saint-Leu;RW:Kigali,Butare,Gisenyi,Musanze;SB:Honiara,Gizo,Auki,Munda;" +
        "SC:Victoria,Anse Royale,Beau Vallon,Praslin;SD:Khartoum,Omdurman,Port Sudan,Kassala;SH:Jamestown,Longwood,Half Tree Hollow;SJ:Longyearbyen,Barentsburg,Ny-Ålesund;" +
        "SL:Freetown,Kenema,Makeni,Koidu;SM:San Marino,Serravalle,Borgo Maggiore,Dogana;SO:Mogadishu,Hargeisa,Bosaso,Kismayo,Garowe;SR:Paramaribo,Lelydorp,Moengo,Albina;" +
        "SS:Juba,Malakal,Yei,Rumbek;ST:São Tomé,Santo António,Trindade,Neves;SV:San Salvador,Santa Ana,San Miguel,Sonsonate;SX:Philipsburg,Simpson Bay,Cole Bay,Cay Hill;" +
        "SY:Damascus,Aleppo,Homs,Latakia,Hama,Tartus;SZ:Mbabane,Manzini,Lobamba,Siteki;TC:Cockburn Town,Grace Bay,Grand Turk,Providenciales;TD:N'Djamena,Moundou,Sarh,Abéché;" +
        "TG:Lomé,Kara,Sokodé,Kpalimé;TJ:Dushanbe,Khujand,Bokhtar,Kulob;TK:Atafu,Nukunonu,Fakaofo;TL:Dili,Baucau,Maliana,Suai;TM:Ashgabat,Türkmenabat,Daşoguz,Balkanabat;" +
        "TO:Nuku'alofa,Neiafu,Pangai,Vaini;TT:Port of Spain,San Fernando,Chaguanas,Arima,Tobago;TV:Funafuti,Vaiaku,Nanumea,Vaitupu;TZ:Dar es Salaam,Dodoma,Arusha,Mwanza,Zanzibar;" +
        "UG:Kampala,Entebbe,Jinja,Gulu,Mbarara;VA:Vatican;VC:Kingstown,Bequia,Calliaqua,Arnos Vale;VG:Road Town,Spanish Town,Virgin Gorda,Anegada;" +
        "VI:Charlotte Amalie,Christiansted,Frederiksted,Cruz Bay;VU:Port Vila,Luganville,Isangel,Lakatoro;WF:Mata Utu,Leava,Hihifo;WS:Apia,Salelologa,Vaitele,Faleula;" +
        "XK:Pristina,Prizren,Peja,Gjakova,Mitrovica;YE:Sana'a,Aden,Taiz,Hodeidah,Mukalla;YT:Mamoudzou,Dzaoudzi,Koungou,Sada;ZM:Lusaka,Kitwe,Ndola,Livingstone,Kabwe;" +
        "ZW:Harare,Bulawayo,Mutare,Gweru,Masvingo"

    private val towns: Map<String, List<String>> by lazy { TABLE.split(';').associate { it.substringBefore(':') to it.substringAfter(':').split(',') } }

    /** The country's towns; its own name (or its code, for long names) when none is listed. */
    fun of(code: String): List<String> = towns[code] ?: listOf(GameData.countries[code]?.name?.takeIf { it.length <= 14 } ?: code)
}
