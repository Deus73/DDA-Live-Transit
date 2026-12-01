package com.dda.livetransit.ui.taxi

data class TaxiCompany(
    val name: String,
    val phone: String,
    val municipality: String, // Gemeente in Zeeland of grensgebied
    val place: String,
    val region: String, // Walcheren, Zuid-Beveland, Noord-Beveland, Schouwen-Duiveland, Tholen, Zeeuws-Vlaanderen
    val waterGroup: String, // NOORD = boven Westerschelde, ZUID = Zeeuws-Vlaanderen
    val services: List<String> = emptyList(),
    val extraMunicipalities: List<String> = emptyList(), // ook tonen bij deze gemeenten (grens)
)

object TaxiData {
    val all: List<TaxiCompany> = listOf(
        // Middelburg / Walcheren
        TaxiCompany("Nedertaxi Zeeland Middelburg", "0659648803", "Middelburg", "Middelburg", "Walcheren", "NOORD", listOf("trouw/rouw")),
        TaxiCompany("TaxiCozy Middelburg", "0633803700", "Middelburg", "Middelburg", "Walcheren", "NOORD"),
        TaxiCompany("Taxi Nico Middelburg", "0623445584", "Middelburg", "Middelburg", "Walcheren", "NOORD"),
        TaxiCompany("Taxi Dennis Zeeland", "0611714183", "Middelburg", "Middelburg", "Walcheren", "NOORD", listOf("groepsvervoer", "trouw/rouw")),
        TaxiCompany("Taxi Mo", "0638252679", "Middelburg", "Middelburg", "Walcheren", "NOORD"),
        TaxiCompany("At Nedertaxi Middelburg", "0636191949", "Middelburg", "Middelburg", "Walcheren", "NOORD"),
        TaxiCompany("Taxi Selen", "0655555320", "Middelburg", "Middelburg", "Walcheren", "NOORD"),
        TaxiCompany("Taxi Anwari", "0687756013", "Middelburg", "Middelburg", "Walcheren", "NOORD"),
        TaxiCompany("YELLER Middelburg", "0118222222", "Middelburg", "Middelburg", "Walcheren", "NOORD"),
        TaxiCompany("Zeeland Cabs", "0645289357", "Middelburg", "Middelburg", "Walcheren", "NOORD"),
        TaxiCompany("A Budget Travel Taxi", "0630101015", "Middelburg", "Middelburg", "Walcheren", "NOORD"),
        TaxiCompany("Bizon Personenvervoer", "0118613900", "Middelburg", "Middelburg", "Walcheren", "NOORD"),
        // Vlissingen / Walcheren
        TaxiCompany("Taxi Livo", "0118635800", "Vlissingen", "Vlissingen", "Walcheren", "NOORD", listOf("luchthaven", "rolstoel", "zorg", "zakelijk")),
        TaxiCompany("Anjer taxi", "0642141320", "Vlissingen", "Vlissingen", "Walcheren", "NOORD"),
        TaxiCompany("Taxi rapid", "0118856887", "Vlissingen", "Vlissingen", "Walcheren", "NOORD"),
        TaxiCompany("Taxicentrale Altena", "0118460606", "Vlissingen", "Vlissingen", "Walcheren", "NOORD"),
        TaxiCompany("Taxi John Vlissingen", "0616458573", "Vlissingen", "Vlissingen", "Walcheren", "NOORD"),
        // Veere / Walcheren-Noord
        TaxiCompany("Poppe Taxi Piet", "0613058472", "Veere", "Grijpskerke", "Walcheren", "NOORD"),
        TaxiCompany("Taxi Selen Kamperland", "0655555320", "Noord-Beveland", "Kamperland", "Noord-Beveland", "NOORD"),
        // Goes / Zuid-Beveland
        TaxiCompany("Taxi Hilani", "0682706491", "Goes", "Goes", "Zuid-Beveland", "NOORD"),
        TaxiCompany("Kees van der Endt Classic Service", "0113603918", "Goes", "Goes", "Zuid-Beveland", "NOORD"),
        TaxiCompany("Taxi Service ZLD", "0113450000", "Goes", "Goes", "Zuid-Beveland", "NOORD"),
        TaxiCompany("Taxi Anwari Goes", "0687756013", "Goes", "Goes", "Zuid-Beveland", "NOORD", listOf("luchthaven", "groepsvervoer", "trouw/rouw")),
        TaxiCompany("Taxi Service Goes", "0610881235", "Goes", "Goes", "Zuid-Beveland", "NOORD"),
        TaxiCompany("Taxi ZuidWest", "0644991712", "Goes", "Goes", "Zuid-Beveland", "NOORD"),
        TaxiCompany("Taxi De Koster", "0113695069", "Goes", "Goes", "Zuid-Beveland", "NOORD"),
        TaxiCompany("Taxi Steketee", "0113383000", "Goes", "Goes", "Zuid-Beveland", "NOORD"),
        // Kapelle / Zuid-Beveland
        TaxiCompany("Taxi Kole Midden Zeeland", "0113561324", "Kapelle", "Kapelle", "Zuid-Beveland", "NOORD"),
        // Borsele / Zuid-Beveland
        TaxiCompany("AMZ Touringcars", "0113351551", "Borsele", "Borssele", "Zuid-Beveland", "NOORD", listOf("zakelijk", "touringcar")),
        // Terneuzen / Zeeuws-Vlaanderen
        TaxiCompany("Airport-taxi Luchthavenvervoer", "0622151657", "Terneuzen", "Terneuzen", "Zeeuws-Vlaanderen", "ZUID", listOf("luchthaven")),
        TaxiCompany("Taxi pascal Terneuzen", "0641031324", "Terneuzen", "Terneuzen", "Zeeuws-Vlaanderen", "ZUID"),
        TaxiCompany("Citax Tiel B.V. (Terneuzen)", "0115728827", "Terneuzen", "Terneuzen", "Zeeuws-Vlaanderen", "ZUID"),
        TaxiCompany("Groede", "0882358010", "Terneuzen", "Terneuzen", "Zeeuws-Vlaanderen", "ZUID"),
        TaxiCompany("IBEA Taxi", "0115690510", "Terneuzen", "Terneuzen", "Zeeuws-Vlaanderen", "ZUID"),
        TaxiCompany("Regiotaxi Hulst Sluis Terneuzen", "0115455000", "Terneuzen", "Terneuzen", "Zeeuws-Vlaanderen", "ZUID", listOf("zorg")),
        TaxiCompany("Verenigde Bootlieden", "0115617925", "Terneuzen", "Terneuzen", "Zeeuws-Vlaanderen", "ZUID"),
        TaxiCompany("TaxiCom Zeeuws-Vlaanderen", "0115675150", "Terneuzen", "Terneuzen", "Zeeuws-Vlaanderen", "ZUID"),
        // Hulst / Zeeuws-Vlaanderen
        TaxiCompany("Concorde Taxi Hulst", "0613311114", "Hulst", "Hulst", "Zeeuws-Vlaanderen", "ZUID"),
        TaxiCompany("Taxi Boehlé", "0114300000", "Hulst", "Hulst", "Zeeuws-Vlaanderen", "ZUID", listOf("zorg", "maatwerk")),
        // Sluis / Zeeuws-Vlaanderen
        TaxiCompany("Taxi Service Sluis", "0614637719", "Sluis", "Sluis", "Zeeuws-Vlaanderen", "ZUID"),
        TaxiCompany("Taxi DLS Oostburg", "0614637719", "Sluis", "Oostburg", "Zeeuws-Vlaanderen", "ZUID"),
        TaxiCompany("Taxi Marc Knokke", "+32476602000", "Knokke-Heist (BE)", "Knokke-Heist", "Grens BE", "ZUID", listOf("grens BE"), extraMunicipalities = listOf("Sluis")),
        TaxiCompany("STREET TAXI KNOKKE", "+32489593682", "Knokke-Heist (BE)", "Knokke-Heist", "Grens BE", "ZUID", listOf("grens BE"), extraMunicipalities = listOf("Sluis")),
        TaxiCompany("Taxi Runa Knokke", "+32486407279", "Knokke-Heist (BE)", "Knokke-Heist", "Grens BE", "ZUID", listOf("grens BE"), extraMunicipalities = listOf("Sluis")),
        TaxiCompany("Brugge Taxi", "+32468410664", "Brugge (BE)", "Brugge", "Grens BE", "ZUID", listOf("grens BE"), extraMunicipalities = listOf("Sluis")),
        TaxiCompany("Centraal Taxi Brugge", "+32472645512", "Brugge (BE)", "Brugge", "Grens BE", "ZUID", listOf("grens BE"), extraMunicipalities = listOf("Sluis")),
        TaxiCompany("Taxi Service Rapide", "0118469448", "Middelburg", "Oost-Souburg", "Walcheren", "NOORD", listOf("24/7")),
        TaxiCompany("Taxi Taxi Vlissingen", "0118234444", "Middelburg", "Oost-Souburg", "Walcheren", "NOORD"),
        // Tholen
        TaxiCompany("Tholen Bus Hub", "", "Tholen", "Tholen", "Tholen", "NOORD"),
        // Schouwen-Duiveland
        TaxiCompany("Taxi de Vlieger", "0111651212", "Schouwen-Duiveland", "Zierikzee", "Schouwen-Duiveland", "NOORD", listOf("luchthaven", "rolstoel", "zorg", "groepsvervoer")),
        TaxiCompany("Taxi De Westhoek", "0111651212", "Schouwen-Duiveland", "Zierikzee", "Schouwen-Duiveland", "NOORD"),
    )

    val municipalities: List<String> = listOf(
        "Middelburg", "Vlissingen", "Veere", "Noord-Beveland", "Goes", "Kapelle",
        "Borsele", "Reimerswaal", "Tholen", "Schouwen-Duiveland",
        "Terneuzen", "Hulst", "Sluis"
    )
}
