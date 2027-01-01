package com.boogilog.api.hompy.home.dto;

import com.boogilog.api.hompy.home.HomeIntro;

public record IntroResponse(String intro, String bgmTitle, String bgmUrl, String nickname) {

    public static IntroResponse from(HomeIntro h) {
        return new IntroResponse(h.getIntro(), h.getBgmTitle(), h.getBgmUrl(), h.getNickname());
    }
}
