package com.deli.backend.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.deli.backend.auth.AuthenticatedUser;
import com.deli.backend.auth.PasswordResetService;
import com.deli.backend.auth.RefreshTokenService;
import com.deli.backend.auth.Role;
import com.deli.backend.auth.entities.RevocationReason;
import com.deli.backend.common.exceptions.ConflictException;
import com.deli.backend.common.exceptions.ForbiddenException;
import com.deli.backend.common.exceptions.ValidationException;
import com.deli.backend.user.dtos.InviteUserRequest;
import com.deli.backend.user.dtos.UpdateUserRequest;
import com.deli.backend.user.entities.User;

@ExtendWith(MockitoExtension.class)
class UserManagementServiceTest {

    @Mock
    private UserRepository repo;
    @Mock
    private UserService userService;
    @Mock
    private PasswordResetService passwordResets;
    @Mock
    private RefreshTokenService refreshTokens;
    @Mock
    private RecoveryEmailService recoveryEmails;

    @InjectMocks
    private UserManagementService service;

    private static User user(Role role) {
        User user = new User(role.name().toLowerCase() + "@deli.test", "hash", role.name(), role);
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        user.setActive(true);
        return user;
    }

    private static AuthenticatedUser actor(User user) {
        return new AuthenticatedUser(user.getId(), user.getRole().name());
    }

    private void stored(User target) {
        lenient().when(repo.findForUpdate(target.getId())).thenReturn(Optional.of(target));
        lenient().when(repo.saveAndFlush(target)).thenReturn(target);
    }

    private static UpdateUserRequest change(String role, Boolean active) {
        return new UpdateUserRequest(null, null, role, active, null);
    }

    // --- invite

    @Test
    void invite_adminInvitesAnEditor_createsAndEmails() {
        User admin = user(Role.ADMIN);
        User invited = user(Role.EDITOR);
        when(userService.createInvited("new@deli.test", "New Person", Role.EDITOR, null)).thenReturn(invited);

        service.invite(actor(admin), new InviteUserRequest("New Person", "New@Deli.test", "EDITOR", null));

        verify(passwordResets).sendInvite(invited);
    }

    @Test
    void invite_adminInvitesAnAdmin_isForbidden() {
        assertThatThrownBy(() -> service.invite(actor(user(Role.ADMIN)),
                new InviteUserRequest("X", "x@deli.test", "ADMIN", null)))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("Only the maintainer");
        verify(userService, never()).createInvited(any(), any(), any(), any());
    }

    @Test
    void invite_maintainerInvitesAnAdmin_isAllowed() {
        when(userService.createInvited(any(), any(), any(), any())).thenReturn(user(Role.ADMIN));

        service.invite(actor(user(Role.MAINTAINER)), new InviteUserRequest("X", "x@deli.test", "ADMIN", null));

        verify(passwordResets).sendInvite(any());
    }

    @Test
    void invite_withARecoveryEmail_storesIt_andEmailsAConfirmation() {
        User invited = user(Role.EDITOR);
        invited.setRecoveryEmail("x.personal@example.org");
        when(userService.createInvited(any(), any(), any(), any())).thenReturn(invited);

        service.invite(actor(user(Role.ADMIN)),
                new InviteUserRequest("X", "x@deli.test", "EDITOR", " X.Personal@Example.org "));

        verify(userService).createInvited("x@deli.test", "X", Role.EDITOR, "x.personal@example.org");
        verify(passwordResets).sendInvite(invited);
        verify(recoveryEmails).sendConfirmation(invited);
    }

    @Test
    void invite_withoutARecoveryEmail_sendsNoConfirmation() {
        when(userService.createInvited(any(), any(), any(), any())).thenReturn(user(Role.EDITOR));

        service.invite(actor(user(Role.ADMIN)), new InviteUserRequest("X", "x@deli.test", "EDITOR", null));

        verify(recoveryEmails, never()).sendConfirmation(any());
    }

    @Test
    void invite_recoveryEmailSameAsTheEmail_isInvalidOnRecoveryEmail() {
        assertThatThrownBy(() -> service.invite(actor(user(Role.ADMIN)),
                new InviteUserRequest("X", "x@deli.test", "EDITOR", "X@deli.test")))
                .isInstanceOfSatisfying(ValidationException.class,
                        ex -> assertThat(ex.getErrors()).containsOnlyKeys("recoveryEmail"));
        verify(userService, never()).createInvited(any(), any(), any(), any());
        verify(passwordResets, never()).sendInvite(any());
    }

    @Test
    void invite_blankRecoveryEmail_meansNone() {
        when(userService.createInvited(any(), any(), any(), any())).thenReturn(user(Role.EDITOR));

        service.invite(actor(user(Role.ADMIN)), new InviteUserRequest("X", "x@deli.test", "EDITOR", "  "));

        verify(userService).createInvited("x@deli.test", "X", Role.EDITOR, null);
    }

    @Test
    void invite_aMaintainer_isForbiddenEvenForTheMaintainer() {
        assertThatThrownBy(() -> service.invite(actor(user(Role.MAINTAINER)),
                new InviteUserRequest("X", "x@deli.test", "MAINTAINER", null)))
                .isInstanceOf(ForbiddenException.class);
    }

    // --- update: self

    @Test
    void update_deactivatingYourself_isAConflict() {
        User admin = user(Role.ADMIN);
        stored(admin);

        assertThatThrownBy(() -> service.update(actor(admin), admin.getId(), change(null, false)))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void update_renamingYourself_isAllowed() {
        User admin = user(Role.ADMIN);
        stored(admin);

        service.update(actor(admin), admin.getId(), new UpdateUserRequest("Renamed", null, null, null, null));

        assertThat(admin.getName()).isEqualTo("Renamed");
    }

    // --- update: admins and other accounts

    @Test
    void update_adminDeactivatesAnEditor_revokesTheirSessions() {
        User editor = user(Role.EDITOR);
        stored(editor);

        service.update(actor(user(Role.ADMIN)), editor.getId(), change(null, false));

        assertThat(editor.isActive()).isFalse();
        verify(refreshTokens).revokeAllForUser(editor.getId(), RevocationReason.DEACTIVATED);
    }

    @Test
    void update_adminChangesAnotherAdmin_isForbidden() {
        User other = user(Role.ADMIN);
        stored(other);

        assertThatThrownBy(() -> service.update(actor(user(Role.ADMIN)), other.getId(), change(null, false)))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void update_adminPromotesAnEditorToAdmin_isForbidden() {
        User editor = user(Role.EDITOR);
        stored(editor);

        assertThatThrownBy(() -> service.update(actor(user(Role.ADMIN)), editor.getId(), change("ADMIN", null)))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void update_adminDeactivatesTheSupportAccount_isAllowed_butCantRenameIt() {
        User maintainer = user(Role.MAINTAINER);
        stored(maintainer);
        User admin = user(Role.ADMIN);

        service.update(actor(admin), maintainer.getId(), change(null, false));
        assertThat(maintainer.isActive()).isFalse();

        assertThatThrownBy(() -> service.update(actor(admin), maintainer.getId(),
                new UpdateUserRequest("Hacked", null, null, null, null)))
                .isInstanceOf(ForbiddenException.class);
    }

    // --- update: the maintainer and the last admin

    @Test
    void update_maintainerPromotesAnEditor_isAllowed() {
        User editor = user(Role.EDITOR);
        stored(editor);

        service.update(actor(user(Role.MAINTAINER)), editor.getId(), change("ADMIN", null));

        assertThat(editor.getRole()).isEqualTo(Role.ADMIN);
    }

    @Test
    void update_demotingTheLastActiveAdmin_isAConflict() {
        User admin = user(Role.ADMIN);
        stored(admin);
        when(repo.findActiveForUpdate(Role.ADMIN)).thenReturn(List.of(admin));

        assertThatThrownBy(() -> service.update(actor(user(Role.MAINTAINER)), admin.getId(), change("EDITOR", null)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("only active admin");
        assertThat(admin.getRole()).isEqualTo(Role.ADMIN);
    }

    @Test
    void update_deactivatingOneOfTwoAdmins_isAllowed() {
        User admin = user(Role.ADMIN);
        stored(admin);
        when(repo.findActiveForUpdate(Role.ADMIN)).thenReturn(List.of(admin, user(Role.ADMIN)));

        service.update(actor(user(Role.MAINTAINER)), admin.getId(), change(null, false));

        assertThat(admin.isActive()).isFalse();
    }

    @Test
    void update_emailTakenByAnotherAccount_isAConflict() {
        User editor = user(Role.EDITOR);
        stored(editor);
        when(repo.findByEmailIgnoreCase("taken@deli.test")).thenReturn(Optional.of(user(Role.EDITOR)));

        assertThatThrownBy(() -> service.update(actor(user(Role.ADMIN)), editor.getId(),
                new UpdateUserRequest(null, "taken@deli.test", null, null, null)))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void update_setsAndClearsTheRecoveryEmail() {
        User editor = user(Role.EDITOR);
        stored(editor);
        AuthenticatedUser admin = actor(user(Role.ADMIN));

        service.update(admin, editor.getId(), new UpdateUserRequest(null, null, null, null, "Home@Example.org"));
        assertThat(editor.getRecoveryEmail()).isEqualTo("home@example.org");
        verify(recoveryEmails).sendConfirmation(editor);

        service.update(admin, editor.getId(), new UpdateUserRequest(null, null, null, null, " "));
        assertThat(editor.getRecoveryEmail()).isNull();
        verify(recoveryEmails).sendConfirmation(editor); // still only the once
    }

    @Test
    void update_aNewRecoveryEmail_isUnconfirmedUntilFollowed() {
        User editor = user(Role.EDITOR);
        editor.setRecoveryEmail("old@example.org");
        editor.setRecoveryEmailVerifiedAt(Instant.now());
        stored(editor);

        service.update(actor(user(Role.ADMIN)), editor.getId(),
                new UpdateUserRequest(null, null, null, null, "new@example.org"));

        assertThat(editor.isRecoveryEmailVerified()).isFalse();
        verify(recoveryEmails).sendConfirmation(editor);
    }

    @Test
    void update_theSameRecoveryEmailInAnotherCase_staysConfirmed_andSendsNothing() {
        User editor = user(Role.EDITOR);
        editor.setRecoveryEmail("home@example.org");
        editor.setRecoveryEmailVerifiedAt(Instant.now());
        stored(editor);

        service.update(actor(user(Role.ADMIN)), editor.getId(),
                new UpdateUserRequest(null, null, null, null, "HOME@example.org"));

        assertThat(editor.isRecoveryEmailVerified()).isTrue();
        verify(recoveryEmails, never()).sendConfirmation(any());
    }

    // --- resending the recovery email confirmation

    @Test
    void resendRecoveryEmailConfirmation_forAnUnconfirmedEditor_sendsIt() {
        User editor = user(Role.EDITOR);
        editor.setRecoveryEmail("home@example.org");
        stored(editor);

        service.resendRecoveryEmailConfirmation(actor(user(Role.ADMIN)), editor.getId());

        verify(recoveryEmails).sendConfirmation(editor);
    }

    @Test
    void resendRecoveryEmailConfirmation_withoutOne_orAlreadyConfirmed_isAConflict() {
        User none = user(Role.EDITOR);
        none.setRecoveryEmail(null);
        stored(none);
        User confirmed = user(Role.EDITOR);
        confirmed.setRecoveryEmail("home@example.org");
        confirmed.setRecoveryEmailVerifiedAt(Instant.now());
        stored(confirmed);
        AuthenticatedUser admin = actor(user(Role.ADMIN));

        assertThatThrownBy(() -> service.resendRecoveryEmailConfirmation(admin, none.getId()))
                .isInstanceOf(ConflictException.class).hasMessageContaining("no recovery email");
        assertThatThrownBy(() -> service.resendRecoveryEmailConfirmation(admin, confirmed.getId()))
                .isInstanceOf(ConflictException.class).hasMessageContaining("already confirmed");
        verify(recoveryEmails, never()).sendConfirmation(any());
    }

    @Test
    void resendRecoveryEmailConfirmation_adminForAnotherAdmin_isForbidden_butForThemselves_isAllowed() {
        User other = user(Role.ADMIN);
        other.setRecoveryEmail("other@example.org");
        stored(other);
        User self = user(Role.ADMIN);
        self.setRecoveryEmail("me@example.org");
        stored(self);

        assertThatThrownBy(() -> service.resendRecoveryEmailConfirmation(actor(self), other.getId()))
                .isInstanceOf(ForbiddenException.class);
        service.resendRecoveryEmailConfirmation(actor(self), self.getId());

        verify(recoveryEmails).sendConfirmation(self);
        verify(recoveryEmails, never()).sendConfirmation(other);
    }

    @Test
    void update_recoveryEmailSameAsTheEmail_isInvalidOnRecoveryEmail() {
        User editor = user(Role.EDITOR);
        stored(editor);

        assertThatThrownBy(() -> service.update(actor(user(Role.ADMIN)), editor.getId(),
                new UpdateUserRequest(null, null, null, null, editor.getEmail())))
                .isInstanceOfSatisfying(ValidationException.class,
                        ex -> assertThat(ex.getErrors()).containsOnlyKeys("recoveryEmail"));
    }

    @Test
    void update_emailChangedToTheRecoveryEmail_isInvalidOnEmail() {
        User editor = user(Role.EDITOR);
        editor.setRecoveryEmail("home@example.org");
        stored(editor);

        assertThatThrownBy(() -> service.update(actor(user(Role.ADMIN)), editor.getId(),
                new UpdateUserRequest(null, "home@example.org", null, null, null)))
                .isInstanceOfSatisfying(ValidationException.class,
                        ex -> assertThat(ex.getErrors()).containsOnlyKeys("email"));
    }

    @Test
    void update_adminChangingTheSupportAccountsRecoveryEmail_isForbidden() {
        User maintainer = user(Role.MAINTAINER);
        stored(maintainer);

        assertThatThrownBy(() -> service.update(actor(user(Role.ADMIN)), maintainer.getId(),
                new UpdateUserRequest(null, null, null, null, "home@example.org")))
                .isInstanceOf(ForbiddenException.class);
        assertThat(maintainer.getRecoveryEmail()).isNull();
    }

    // --- invites and resets

    @Test
    void resendInvite_afterThePasswordWasSet_isAConflict() {
        User editor = user(Role.EDITOR);
        editor.setPasswordSetAt(Instant.now());
        stored(editor);

        assertThatThrownBy(() -> service.resendInvite(actor(user(Role.ADMIN)), editor.getId()))
                .isInstanceOf(ConflictException.class);
        verify(passwordResets, never()).sendInvite(any());
    }

    @Test
    void sendPasswordReset_adminForAnAdmin_isForbidden_maintainerForAnAdmin_isAllowed() {
        User admin = user(Role.ADMIN);
        admin.setPasswordSetAt(Instant.now());
        stored(admin);

        assertThatThrownBy(() -> service.sendPasswordReset(actor(user(Role.ADMIN)), admin.getId()))
                .isInstanceOf(ForbiddenException.class);

        service.sendPasswordReset(actor(user(Role.MAINTAINER)), admin.getId());
        verify(passwordResets).sendResetFor(admin);
    }
}
