package com.musinsa.course.domain.enrollment.strategy;

import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "enrollment.strategy=pessimistic")
public class PessimisticStrategyComparsionTest extends StrategyComparsionTest{ }
