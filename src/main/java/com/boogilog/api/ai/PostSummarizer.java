package com.boogilog.api.ai;

import com.boogilog.api.hompy.post.PostRepository;
import java.util.concurrent.CompletableFuture;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 글이 저장된 뒤 뒤에서 AI 요약을 만들어 넣는다 (글쓰기 응답을 기다리게 하지 않음) */
@Slf4j
@Component
public class PostSummarizer {

    private final AiService ai;
    private final PostRepository postRepository;
    private final TransactionTemplate tx;
    private final GeminiClient gemini;

    public PostSummarizer(@Lazy AiService ai, PostRepository postRepository, TransactionTemplate tx, GeminiClient gemini) {
        this.ai = ai;
        this.postRepository = postRepository;
        this.tx = tx;
        this.gemini = gemini;
    }

    public void afterCommit(Long postId, String title, String content) {
        if (!gemini.enabled()) {
            return;
        }
        Runnable job = () -> CompletableFuture.runAsync(() -> {
            try {
                String summary = ai.summarizePost(title, content);
                if (summary != null) {
                    tx.executeWithoutResult(s -> postRepository.findById(postId).ifPresent(p -> p.applyAiSummary(summary)));
                }
            } catch (RuntimeException e) {
                log.warn("글 {} AI 요약 실패: {}", postId, e.getMessage());
            }
        });
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    job.run();
                }
            });
        } else {
            job.run();
        }
    }
}
