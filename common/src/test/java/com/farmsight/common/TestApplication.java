package com.farmsight.common;

import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;

/** The smallest possible service. It gets everything in this module without asking for it. */
@SpringBootConfiguration
@EnableAutoConfiguration
public class TestApplication {}
