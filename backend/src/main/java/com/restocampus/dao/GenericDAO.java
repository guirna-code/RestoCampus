package com.restocampus.dao;

import java.util.*;

public interface GenericDAO<T, ID> {
    T save(T entity);
    T update(T entity);
    Optional<T> findById(ID id);
    List<T> findAll();
    void delete(ID id);
}
