/*! ******************************************************************************
 *
 * Pentaho
 *
 * Copyright (C) 2026 by Pentaho Canada Inc. : http://www.pentaho.com
 *
 * Use of this software is governed by the Business Source License included
 * in the LICENSE.TXT file.
 *
 * Change Date: 2030-06-15
 ******************************************************************************/
package org.pentaho.platform.spring.security.saml.test;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;
import org.opensaml.saml2.core.NameID;
import org.pentaho.platform.spring.security.saml.PentahoSamlUserDetailsService;
import org.pentaho.platform.spring.security.saml.Utils;
import org.springframework.security.authentication.AccountExpiredException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.saml.SAMLCredential;
import org.springframework.security.saml.userdetails.SAMLUserDetailsService;

import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

public class PentahoSamlUserDetailsServiceTest {

  private MockedStatic<Utils> utils;
  private UserDetailsService authorizationProvider;
  private PentahoSamlUserDetailsService service;

  @Before
  public void setUp() {
    utils = mockStatic( Utils.class );
    utils.when( Utils::getDefaultRole ).thenReturn( new SimpleGrantedAuthority( "Authenticated" ) );

    authorizationProvider = mock( UserDetailsService.class );
    when( authorizationProvider.loadUserByUsername( anyString() ) ).thenAnswer(
      invocation -> new User( invocation.getArgument( 0 ), "pw", Collections.emptyList() ) );
    service = new PentahoSamlUserDetailsService( authorizationProvider );
  }

  @After
  public void tearDown() {
    utils.close();
  }

  @Test
  public void reservedUsernamesCannotLogInThroughSaml() {
    for ( String nameId : new String[] { "admin", "Admin", " ADMIN ", "system", "super", "pentahoRepoAdmin" } ) {
      assertThrows( nameId, UsernameNotFoundException.class, () -> service.loadUserBySAML( credential( nameId ) ) );
    }
    verify( authorizationProvider, never() ).loadUserByUsername( anyString() );
  }

  @Test
  public void reservedUsernamesAreCheckedBeforeDelegatingToASamlUserDetailsService() {
    UserDetailsService samlProvider =
      mock( UserDetailsService.class, withSettings().extraInterfaces( SAMLUserDetailsService.class ) );
    service.setUserDetailsService( samlProvider );

    assertThrows( UsernameNotFoundException.class, () -> service.loadUserBySAML( credential( "admin" ) ) );
    verify( (SAMLUserDetailsService) samlProvider, never() ).loadUserBySAML( any() );
  }

  @Test
  public void regularUsersCanLogInThroughSaml() {
    UserDetails user = (UserDetails) service.loadUserBySAML( credential( "jdoe" ) );
    assertEquals( "jdoe", user.getUsername() );
  }

  @Test
  public void reservedUsernamesCanBeConfigured() {
    service.setReservedUsernames( "svc-etl" );

    assertThrows( UsernameNotFoundException.class, () -> service.loadUserBySAML( credential( "svc-etl" ) ) );
    assertEquals( "admin", ( (UserDetails) service.loadUserBySAML( credential( "admin" ) ) ).getUsername() );
  }

  @Test
  public void reservedUsernamesAreStillResolvedOutsideOfSamlLogin() {
    // the platform looks users up by name for non-SAML purposes ( e.g. scheduled jobs running as admin )
    assertEquals( "admin", service.loadUserByUsername( "admin" ).getUsername() );
  }

  @Test
  public void lockedDisabledOrExpiredAccountsCannotLogInThroughSaml() {
    when( authorizationProvider.loadUserByUsername( "locked" ) ).thenReturn(
      new User( "locked", "pw", true, true, true, false, Collections.emptyList() ) );
    when( authorizationProvider.loadUserByUsername( "disabled" ) ).thenReturn(
      new User( "disabled", "pw", false, true, true, true, Collections.emptyList() ) );
    when( authorizationProvider.loadUserByUsername( "expired" ) ).thenReturn(
      new User( "expired", "pw", true, false, true, true, Collections.emptyList() ) );

    assertThrows( LockedException.class, () -> service.loadUserBySAML( credential( "locked" ) ) );
    assertThrows( DisabledException.class, () -> service.loadUserBySAML( credential( "disabled" ) ) );
    assertThrows( AccountExpiredException.class, () -> service.loadUserBySAML( credential( "expired" ) ) );
  }

  @Test
  public void accountStatusIsPreservedOutsideOfSamlLogin() {
    when( authorizationProvider.loadUserByUsername( "locked" ) ).thenReturn(
      new User( "locked", "pw", true, true, true, false, Collections.emptyList() ) );

    assertFalse( service.loadUserByUsername( "locked" ).isAccountNonLocked() );
  }

  @Test
  public void aliasResolvingToAReservedAccountCannotLogInThroughSaml() {
    when( authorizationProvider.loadUserByUsername( "administrator-alias" ) ).thenReturn(
      new User( "admin", "pw", Collections.emptyList() ) );

    assertThrows( UsernameNotFoundException.class,
      () -> service.loadUserBySAML( credential( "administrator-alias" ) ) );
  }

  @Test
  public void tenantQualifiedReservedUsernamesCannotLogInThroughSaml() {
    assertThrows( UsernameNotFoundException.class,
      () -> service.loadUserBySAML( credential( "admin-/pentaho/tenant0" ) ) );
    assertThrows( UsernameNotFoundException.class,
      () -> service.loadUserBySAML( credential( "admin_/pentaho/tenant0" ) ) );
  }

  @Test
  public void samlUserDetailsServiceResultIsCheckedToo() {
    UserDetailsService samlProvider =
      mock( UserDetailsService.class, withSettings().extraInterfaces( SAMLUserDetailsService.class ) );
    service.setUserDetailsService( samlProvider );

    when( ( (SAMLUserDetailsService) samlProvider ).loadUserBySAML( any() ) ).thenReturn(
      new User( "admin", "pw", Collections.emptyList() ) );
    assertThrows( UsernameNotFoundException.class, () -> service.loadUserBySAML( credential( "jdoe" ) ) );

    when( ( (SAMLUserDetailsService) samlProvider ).loadUserBySAML( any() ) ).thenReturn(
      new User( "jdoe", "pw", true, true, true, false, Collections.emptyList() ) );
    assertThrows( LockedException.class, () -> service.loadUserBySAML( credential( "jdoe" ) ) );
  }

  @Test
  public void samlUserDetailsServiceIsCalledOnce() {
    UserDetailsService samlProvider =
      mock( UserDetailsService.class, withSettings().extraInterfaces( SAMLUserDetailsService.class ) );
    UserDetails jdoe = new User( "jdoe", "pw", Collections.emptyList() );
    when( ( (SAMLUserDetailsService) samlProvider ).loadUserBySAML( any() ) ).thenReturn( jdoe );
    service.setUserDetailsService( samlProvider );

    assertSame( jdoe, service.loadUserBySAML( credential( "jdoe" ) ) );
    verify( (SAMLUserDetailsService) samlProvider, times( 1 ) ).loadUserBySAML( any() );
  }

  private static SAMLCredential credential( String nameIdValue ) {
    NameID nameId = mock( NameID.class );
    when( nameId.getValue() ).thenReturn( nameIdValue );
    SAMLCredential credential = mock( SAMLCredential.class );
    when( credential.getNameID() ).thenReturn( nameId );
    return credential;
  }
}
