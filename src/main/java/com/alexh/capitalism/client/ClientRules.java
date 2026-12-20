package com.alexh.capitalism.client;

import com.alexh.capitalism.core.ServerRules;

import java.util.List;

// The server's rules (and the death tax) as sent at login (network/RulesPacket); the defaults until then.
public final class ClientRules {

    public static volatile List<String> rules = ServerRules.DEFAULTS;
    // the death tax, percent (server config; 0 = off)
    public static volatile int deathTaxPercent = 0;
    // the most one death can cost, in gold (deathTaxCap)
    public static volatile int deathTaxCap = 90;
    // the admin has started the game (core/WorldStart, sent with the job gate): until then the clock and calendar are hidden
    public static volatile boolean gameStarted = false;

    private ClientRules() {
    }
}