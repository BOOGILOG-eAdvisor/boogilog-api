package com.boogilog.api.member.user;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MemberUserRepository extends JpaRepository<User, Long> {
}
