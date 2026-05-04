package com.hackerrank.sample.domain.command;

import org.springframework.data.domain.Pageable;

public record FindAllProductsCommand(String filter, Pageable pageable) {}
