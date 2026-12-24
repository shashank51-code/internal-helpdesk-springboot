package com.shashank.helpdesk.repo;
import com.shashank.helpdesk.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface UserRepository extends JpaRepository<AppUser,Long> {
    Optional<AppUser> findByUsername(String username);
    List<AppUser> findByRoleInOrderByDisplayNameAsc(Collection<Role> roles);
}
