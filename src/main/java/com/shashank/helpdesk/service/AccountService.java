package com.shashank.helpdesk.service;

import com.shashank.helpdesk.domain.*;
import com.shashank.helpdesk.repo.UserRepository;
import com.shashank.helpdesk.web.ApiException;
import com.shashank.helpdesk.web.ApiModels.Signup;
import com.shashank.helpdesk.web.ApiModels.UserView;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Service
public class AccountService {
    private final UserRepository users;
    private final PasswordEncoder passwords;
    public AccountService(UserRepository users, PasswordEncoder passwords){this.users=users;this.passwords=passwords;}
    public UserView signup(Signup input){
        String username=input.username().toLowerCase(Locale.ROOT);
        String name=input.displayName().strip();
        String password=input.password();
        if(name.length()<2||name.codePoints().anyMatch(Character::isISOControl))throw new ApiException(HttpStatus.BAD_REQUEST,"Enter a valid display name.");
        if(password.getBytes(StandardCharsets.UTF_8).length>72||password.codePoints().noneMatch(Character::isLetter)||password.codePoints().noneMatch(Character::isDigit))throw new ApiException(HttpStatus.BAD_REQUEST,"Use 8–72 bytes with at least one letter and one digit.");
        if(users.findByUsername(username).isPresent())throw duplicate();
        try{
            AppUser saved=users.saveAndFlush(new AppUser(username,name,passwords.encode(password),Role.REQUESTER));
            return new UserView(saved.getId(),saved.getUsername(),saved.getDisplayName(),saved.getRole());
        }catch(DataIntegrityViolationException e){throw duplicate();}
    }
    private ApiException duplicate(){return new ApiException(HttpStatus.CONFLICT,"That username is already taken. Choose another.");}
}
