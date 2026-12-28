package com.restocampus.functional;

import com.restocampus.model.*;
import java.util.List;

public final class People {
    private People() {}
    public static <T extends Personne> List<T> active(List<T> people) {
        return people.stream().filter(Personne::isActif).toList();
    }
    public static void collectStudents(List<? extends Personne> source, List<? super Client> target) {
        java.util.function.Consumer<Client> append = target::add;
        source.stream().filter(Client.class::isInstance).map(Client.class::cast).forEach(append);
    }
}
