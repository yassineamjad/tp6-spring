package edu.mlia.mvc;

import org.springframework.data.jpa.repository.JpaRepository;

interface DirectoryRepository extends JpaRepository<DirectoryUser, Long> {}
