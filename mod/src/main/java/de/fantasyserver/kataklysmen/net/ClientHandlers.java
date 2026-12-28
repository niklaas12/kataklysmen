package de.fantasyserver.kataklysmen.net;

import de.fantasyserver.kataklysmen.client.ClientState;

/** Bruecke zum Client-Code, damit der Server keine Client-Klassen laedt. */
final class ClientHandlers {
    private ClientHandlers() {}

    static void state(StatePayload p) {
        ClientState.accept(p);
    }

    static void config(ConfigPayload p) {
        de.fantasyserver.kataklysmen.client.ServerWerte.accept(p);
    }

    static void debuffs(DebuffPayload p) {
        ClientState.acceptDebuffs(p);
    }

    static void kampfEffekt(KampfEffekt p) {
        de.fantasyserver.kataklysmen.client.BodenZeichen.accept(p);
    }

    static void aufgabe(AufgabeAnzeige p) {
        de.fantasyserver.kataklysmen.client.ZielHud.accept(p);
    }
}
