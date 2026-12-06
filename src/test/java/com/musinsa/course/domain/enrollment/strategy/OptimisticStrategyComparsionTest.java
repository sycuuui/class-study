package com.musinsa.course.domain.enrollment.strategy;

import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "enrollment.strategy=optimistic")
public class OptimisticStrategyComparsionTest extends StrategyComparsionTest{
}
