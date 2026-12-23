package com.boogilog.api.hompy.minihome;

import com.boogilog.api.member.privacy.PrivacySetting;
import com.boogilog.api.member.privacy.Visibility;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * 미니홈피 탐색용 조회. 공개 설정·트랙 테이블을 읽기만 한다.
 */
public interface MinihomeLookupRepository extends JpaRepository<PrivacySetting, Long> {

    /** 공개한 사람들 (HOMEPAGE, FORK) */
    List<PrivacySetting> findByVisibilityIn(Collection<Visibility> visibilities);

    /** 이 트랙을 1·2트랙 중 하나로 고른 사람들의 userId */
    @Query("select t.userId from StudentTrack t where t.academicUnitId = :unitId")
    List<Long> findUserIdsByTrack(@Param("unitId") String unitId);
}
