package com.nexalink.isp.identity.application;

/** One effective permission granted to an authenticated user. */
public record Permission(String code, String scope) {}
