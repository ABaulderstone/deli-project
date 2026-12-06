package com.deli.backend.auth;

/**
 * Staff roles, highest first. The hierarchy ({@code SecurityConfiguration.roleHierarchy}) means
 * each role has every permission of the ones below it.
 * <ul>
 * <li>{@code MAINTAINER}: the person who keeps the system running (support). Signs in with a
 * password <b>and</b> a two-factor code.</li>
 * <li>{@code ADMIN}: the client (owner or manager).</li>
 * <li>{@code EDITOR}: staff who edit the catalog.</li>
 * </ul>
 */
public enum Role {
    MAINTAINER,
    ADMIN,
    EDITOR
}