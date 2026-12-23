package com.boogilog.api.roadmap.recommend;

/** 한국어 조사 붙이기: 받침 있으면 앞의 것(을·과·이), 없으면 뒤의 것(를·와·가) */
public final class Josa {

    private Josa() {
    }

    public static String attach(String word, String withFinal, String withoutFinal) {
        if (word == null || word.isEmpty()) {
            return "";
        }
        char last = word.charAt(word.length() - 1);
        boolean hasFinal;
        if (last >= 0xAC00 && last <= 0xD7A3) {
            hasFinal = (last - 0xAC00) % 28 != 0;
        } else {
            hasFinal = Character.isDigit(last) && "0136780".indexOf(last) >= 0;
        }
        return word + (hasFinal ? withFinal : withoutFinal);
    }
}
