/*
 * Copyright (c) 2020. BoostTag E.I.R.L. Romell D.Z.
 * All rights reserved
 * porftolio.romellfudi.com
 */

package callout.commcare.org.sendussd.main;

/**
 * Dao Object
 *
 * @author Romell Domínguez
 * @version 1.1.c 8/25/20
 * @since 1.0.a
 */
public class Dao {
    private String language;
    private String phoneNumber;
    private String result;

    public Dao() {
        phoneNumber = "";
        result = "";
        language = "";
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public String getLanguage() {
        return language;
    }

    public void setPhoneNumber(String phoneNumber) {
        this.phoneNumber = phoneNumber;
    }

    public void setLanguage(String language) { this.language = language; }

    public String getResult() {
        return result;
    }

}
