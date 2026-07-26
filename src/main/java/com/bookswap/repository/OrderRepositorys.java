package com.bookswap.repository;


import com.bookswap.entity.Ordersp;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepositorys
        extends JpaRepository<Ordersp,Long> {
}