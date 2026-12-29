/*
 * Kobyte Launcher, a fork of ATLauncher - https://github.com/Master3307/KobyteLauncher
 * Copyright (C) 2026 Korbinian Hirmer and Kobyte Launcher contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package com.atlauncher.security;

import org.mini2Dx.gettext.GetText;

/**
 * Something in a mod that malware does too.
 *
 * The names are saved with the results of earlier scans.
 */
public enum Sign {
    VIRUS(true),
    KNOWN_MALWARE(true),
    SENDS_LOGIN(true),
    READS_BROWSER(true),
    PASSWORD_TOOLS(true),
    FAKE_MAKER(true),
    HIDES_CODE(true),
    AVOIDS_ANALYSIS(true),
    BECOMES_ADMIN(true),
    TURNS_OFF_PROTECTION(true),
    HIDES_ADDRESS(true),
    STARTS_WITH_COMPUTER(true),
    HIDDEN_COMMANDS(true),
    HIDDEN_PROGRAM(true),
    PROGRAM(false),
    COMMANDS(false),
    LOADS_CODE(false),
    SPIES(false),
    CONTROLS_WINDOWS(false),
    OBSCURE_NAMES(false),
    ENCRYPTED_DATA(false),
    STARTS_ALONE(false),
    HOOKS_JAVA(false),
    SENDS_MESSAGES(false),
    UNREADABLE(false);

    /**
     * If this is worth a warning before the game starts. The others also happen in good mods, so only the tool that was
     * asked to scan shows them.
     */
    public final boolean dangerous;

    /**
     * If there is no doubt, so that the launcher doesn't start the game at all
     */
    public boolean isCertain() {
        return this == VIRUS || this == KNOWN_MALWARE;
    }

    Sign(boolean dangerous) {
        this.dangerous = dangerous;
    }

    /**
     * What it means, for people who don't program
     */
    public String describe() {
        switch (this) {
            case VIRUS:
                return GetText.tr("It is infected with Fractureiser, a known virus.");
            case KNOWN_MALWARE:
                return GetText.tr("It is malware that steals passwords and lets a stranger control your computer.");
            case AVOIDS_ANALYSIS:
                return GetText.tr("It checks if someone is watching what it does.");
            case TURNS_OFF_PROTECTION:
                return GetText.tr("It can turn off your antivirus or firewall.");
            case SPIES:
                return GetText.tr("It can watch your screen, your camera or everything you type, also outside the game.");
            case CONTROLS_WINDOWS:
                return GetText.tr("It can control Windows and other programs, which a mod hardly ever needs.");
            case OBSCURE_NAMES:
                return GetText.tr("Its code has meaningless names, so that nobody can read what it does.");
            case ENCRYPTED_DATA:
                return GetText.tr("It brings encrypted data, so nobody can see what is in it.");
            case STARTS_ALONE:
                return GetText.tr("It is also a program that starts with a double click, which a mod doesn't need.");
            case HOOKS_JAVA:
                return GetText.tr("It can change Java itself before the game starts, which a mod hardly ever needs.");
            case SENDS_LOGIN:
                return GetText.tr("It can read your Minecraft login and send messages to a stranger's chat.");
            case READS_BROWSER:
                return GetText.tr("It reads passwords, cookies or crypto wallets.");
            case PASSWORD_TOOLS:
                return GetText.tr("It has the tools to read the passwords saved in your browser.");
            case FAKE_MAKER:
                return GetText.tr("It pretends to come from Mojang or Fabric.");
            case HIDES_CODE:
                return GetText.tr("It has encrypted code in it, so nobody can see what it does.");
            case BECOMES_ADMIN:
                return GetText.tr("It tries to become administrator of your computer without asking.");
            case HIDES_ADDRESS:
                return GetText.tr("It hides an address it sends something to.");
            case STARTS_WITH_COMPUTER:
                return GetText.tr("It can make a program start together with your computer.");
            case HIDDEN_COMMANDS:
                return GetText.tr("It runs hidden commands on your computer.");
            case HIDDEN_PROGRAM:
                return GetText.tr("It has a Windows program in it that pretends to be another file.");
            case PROGRAM:
                return GetText.tr("It has a Windows program in it.");
            case COMMANDS:
                return GetText.tr("It can run commands on your computer.");
            case LOADS_CODE:
                return GetText.tr("It can load more code from the internet.");
            case SENDS_MESSAGES:
                return GetText.tr("It can send messages to Discord or Telegram.");
            default:
                return GetText.tr("Parts of it couldn't be read.");
        }
    }
}
