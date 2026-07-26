-- Fix: Widen orders.status column to fit new enum values
-- Run this in your MySQL database before restarting the backend

USE bookswap;

ALTER TABLE orders 
    MODIFY COLUMN status VARCHAR(50) NOT NULL;

-- Verify the change
DESCRIBE orders;
