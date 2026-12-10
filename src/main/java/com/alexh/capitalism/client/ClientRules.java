package com.alexh.capitalism.client;

import com.alexh.capitalism.core.ServerRules;

import java.util.List;

// The server's rules (and the Blood Moon Insurance price) as sent at login (network/RulesPacket); the defaults until then.
public final class ClientRules {

    public static volatile List<String> rules = ServerRules.DEFAULTS;
    // Blood Moon Insurance's one-time price in gold (server config), -1 until the server sends it
    public static volatile int bloodMoonInsurancePrice = -1;
    // the uninsured death tax, percent (server config)
    public static volatile int deathTaxPercent = 25;
    // the most one death can cost, in gold (deathTaxCap)
    public static volatile int deathTaxCap = 90;
    // the admin has started the game (core/WorldStart, sent with the job gate): until then the clock and calendar are hidden
    public static volatile boolean gameStarted = false;

    private ClientRules() {
    }
}