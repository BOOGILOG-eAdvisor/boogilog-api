package com.boogilog.api.hompy.minihome;

import org.springframework.data.jpa.repository.JpaRepository;

public interface HomepageLikeRepository extends JpaRepository<HomepageLike, HomepageLike.Key> {

    long countByOwnerUserId(Long ownerUserId);
}
