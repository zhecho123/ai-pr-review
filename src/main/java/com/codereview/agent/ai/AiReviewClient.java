package com.codereview.agent.ai;

import com.codereview.agent.model.ReviewMode;
import com.codereview.agent.model.ReviewResult;

public interface AiReviewClient {

    ReviewResult reviewDiff(String diff, ReviewMode mode);
}
