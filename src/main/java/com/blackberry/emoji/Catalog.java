package com.blackberry.emoji;

import java.util.List;

/** Local indices for bundled artwork. Network messages use PNG content keys. */
public final class Catalog {
    public static final List<String> NAMES=List.of(
        "alert","angry","breakdown","cheating","confused","dead","doomed","downed","lmao",
        "lucky","nice_job","no_lives","nope","revive_me","same","thanks","unlucky");
    private Catalog() {}
}
