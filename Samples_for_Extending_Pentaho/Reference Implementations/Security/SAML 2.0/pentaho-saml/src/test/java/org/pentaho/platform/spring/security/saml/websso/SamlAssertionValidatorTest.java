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
package org.pentaho.platform.spring.security.saml.websso;

import org.joda.time.DateTime;
import org.junit.Before;
import org.junit.Test;
import org.opensaml.common.SAMLException;
import org.opensaml.saml2.core.Assertion;
import org.opensaml.saml2.core.Issuer;
import org.opensaml.saml2.metadata.SPSSODescriptor;
import org.opensaml.xml.signature.Signature;
import org.springframework.security.saml.context.SAMLMessageContext;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class SamlAssertionValidatorTest {

  private static final long ACCEPTANCE_SECS = 3120;

  private long now;
  private SamlAssertionValidator validator;

  @Before
  public void setUp() {
    now = new DateTime( 2026, 1, 1, 12, 0, 0 ).getMillis();
    validator = new SamlAssertionValidator() {
      @Override
      protected long now() {
        return now;
      }
    };
  }

  @Test
  public void unsignedAssertionInUnsignedResponseIsRejected() {
    assertThrows( SAMLException.class, () -> validator.verifySigned( null, new SAMLMessageContext() ) );
  }

  @Test
  public void unsignedAssertionInSignedResponseIsAccepted() throws Exception {
    SAMLMessageContext context = new SAMLMessageContext();
    context.setInboundSAMLMessageAuthenticated( true );
    validator.verifySigned( null, context );
  }

  @Test
  public void signedAssertionIsAccepted() throws Exception {
    validator.verifySigned( mock( Signature.class ), new SAMLMessageContext() );
  }

  @Test
  public void reusedAssertionIsRejected() throws Exception {
    validator.verifyNotReplayed( assertion( "idp", "id-1", now ), ACCEPTANCE_SECS );
    assertThrows( SAMLException.class,
      () -> validator.verifyNotReplayed( assertion( "idp", "id-1", now ), ACCEPTANCE_SECS ) );
  }

  @Test
  public void sameIdFromAnotherIssuerIsAccepted() throws Exception {
    validator.verifyNotReplayed( assertion( "idp-a", "id-1", now ), ACCEPTANCE_SECS );
    validator.verifyNotReplayed( assertion( "idp-b", "id-1", now ), ACCEPTANCE_SECS );
  }

  @Test
  public void assertionIdIsRememberedUntilTheAssertionIsNoLongerAcceptable() throws Exception {
    long issued = now;
    validator.verifyNotReplayed( assertion( "idp", "id-1", issued ), ACCEPTANCE_SECS );

    now = issued + ACCEPTANCE_SECS * 1000L - 1;
    assertThrows( SAMLException.class,
      () -> validator.verifyNotReplayed( assertion( "idp", "id-1", issued ), ACCEPTANCE_SECS ) );

    now = issued + ACCEPTANCE_SECS * 1000L + 1;
    validator.verifyNotReplayed( assertion( "idp", "id-1", issued ), ACCEPTANCE_SECS );
  }

  @Test
  public void assertionWithoutIdIsRejected() {
    assertThrows( SAMLException.class,
      () -> validator.verifyNotReplayed( assertion( "idp", null, now ), ACCEPTANCE_SECS ) );
  }

  @Test
  public void expiredIdsArePurgedPeriodicallyRatherThanOnEveryAssertion() throws Exception {
    long start = now;
    validator.verifyNotReplayed( assertion( "idp", "id-1", start ), 1 );
    validator.verifyNotReplayed( assertion( "idp", "id-2", start ), 1 );

    now = start + 5_000; // both expired, but the purge interval has not elapsed
    validator.verifyNotReplayed( assertion( "idp", "id-3", now ), 1 );
    assertEquals( 3, validator.size() );

    now = start + 61_000;
    validator.verifyNotReplayed( assertion( "idp", "id-4", now ), 1 );
    assertEquals( 1, validator.size() );
  }

  @Test
  public void consumerRejectsUnsignedAssertionEvenWhenMetadataDoesNotWantItSigned() {
    SPSSODescriptor spMetadata = mock( SPSSODescriptor.class );
    when( spMetadata.getWantAssertionsSigned() ).thenReturn( false );
    SAMLMessageContext context = new SAMLMessageContext();
    context.setLocalEntityRoleMetadata( spMetadata );

    assertThrows( SAMLException.class,
      () -> new PentahoWebSSOProfileConsumer().verifyAssertionSignature( null, context ) );
    assertThrows( SAMLException.class,
      () -> new PentahoWebSSOProfileConsumerHoK().verifyAssertionSignature( null, context ) );
  }

  @Test
  public void consumerAcceptsUnsignedAssertionInSignedResponse() throws Exception {
    SPSSODescriptor spMetadata = mock( SPSSODescriptor.class );
    when( spMetadata.getWantAssertionsSigned() ).thenReturn( true );
    SAMLMessageContext context = new SAMLMessageContext();
    context.setLocalEntityRoleMetadata( spMetadata );
    context.setInboundSAMLMessageAuthenticated( true );

    new PentahoWebSSOProfileConsumer().verifyAssertionSignature( null, context );
  }

  private static Assertion assertion( String issuerValue, String id, long issueInstant ) {
    Issuer issuer = mock( Issuer.class );
    when( issuer.getValue() ).thenReturn( issuerValue );
    Assertion assertion = mock( Assertion.class );
    when( assertion.getID() ).thenReturn( id );
    when( assertion.getIssuer() ).thenReturn( issuer );
    when( assertion.getIssueInstant() ).thenReturn( new DateTime( issueInstant ) );
    return assertion;
  }
}
