package com.restocampus.services;

import com.restocampus.models.*;
import java.util.List;

public final class People {
    private People() {}
    public static <T extends Personne> List<T> active(List<T> people) {
        return people.stream().filter(Personne::isActif).toList();
    }
    public static void collectStudents(List<? extends Personne> source, List<? super Client> target) {
        source.stream().filter(Client.class::isInstance).map(Client.class::cast).forEach(target::add);
    }
}
