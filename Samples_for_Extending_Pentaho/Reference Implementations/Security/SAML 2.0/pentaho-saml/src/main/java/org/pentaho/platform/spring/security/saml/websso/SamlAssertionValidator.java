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
import org.opensaml.common.SAMLException;
import org.opensaml.saml2.core.Assertion;
import org.opensaml.xml.signature.Signature;
import org.springframework.security.saml.context.SAMLMessageContext;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Security checks applied to every SAML assertion used to authenticate a user, on top of the ones performed by
 * spring-security-saml:
 * <ul>
 *   <li>the Response or the Assertion must be signed, regardless of the WantAssertionsSigned flag of the SP
 *   metadata (spring-security-saml skips signature verification entirely when that flag is false or absent);</li>
 *   <li>an assertion can only be used once while it is still acceptable (replay protection). Assertion ids are
 *   kept in memory, so each node of a cluster tracks its own.</li>
 * </ul>
 * One instance is shared by the Web SSO and Holder-of-Key consumers so that an assertion cannot be replayed
 * through the other profile.
 */
public class SamlAssertionValidator {

  // expired ids are purged at most this often, so a login does not pay for a full scan of the cache
  private static final long PURGE_INTERVAL_MILLIS = 60_000L;

  private final ConcurrentMap<String, Long> usedAssertions = new ConcurrentHashMap<>();
  private final AtomicLong nextPurge = new AtomicLong();

  public void verifySigned( Signature assertionSignature, SAMLMessageContext context ) throws SAMLException {
    if ( assertionSignature == null && !context.isInboundSAMLMessageAuthenticated() ) {
      throw new SAMLException( "Neither the Response nor the Assertion is signed; unsigned assertions are rejected" );
    }
  }

  /**
   * Records the assertion as used, or rejects it if it was already used.
   *
   * @param assertion        an assertion that passed every other validation
   * @param acceptanceInSecs how long after its IssueInstant the consumer still accepts the assertion
   *                         (maxAssertionTime + responseSkew); its id is remembered for that long
   */
  public void verifyNotReplayed( Assertion assertion, long acceptanceInSecs ) throws SAMLException {
    String id = assertion.getID();
    if ( id == null || id.isEmpty() ) {
      throw new SAMLException( "Assertion has no ID; cannot verify that it is not replayed" );
    }
    String issuer = assertion.getIssuer() != null ? assertion.getIssuer().getValue() : "";
    String key = issuer + '\n' + id;

    long now = now();
    DateTime issueInstant = assertion.getIssueInstant();
    long expiry = ( issueInstant != null ? issueInstant.getMillis() : now ) + acceptanceInSecs * 1000L;

    purgeExpired( now );

    boolean[] replayed = { false };
    usedAssertions.compute( key, ( k, usedUntil ) -> {
      if ( usedUntil != null && usedUntil >= now ) {
        replayed[ 0 ] = true;
        return usedUntil;
      }
      return expiry;
    } );
    if ( replayed[ 0 ] ) {
      throw new SAMLException( "Assertion " + id + " has already been used" );
    }
  }

  private void purgeExpired( long now ) {
    long scheduled = nextPurge.get();
    if ( now >= scheduled && nextPurge.compareAndSet( scheduled, now + PURGE_INTERVAL_MILLIS ) ) {
      usedAssertions.values().removeIf( usedUntil -> usedUntil < now );
    }
  }

  int size() {
    return usedAssertions.size();
  }

  protected long now() {
    return System.currentTimeMillis();
  }
}
