package com.boogilog.api.roadmap.completion;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProgramCompletionRepository extends JpaRepository<ProgramCompletion, Long> {

    List<ProgramCompletion> findByUserId(Long userId);
}
