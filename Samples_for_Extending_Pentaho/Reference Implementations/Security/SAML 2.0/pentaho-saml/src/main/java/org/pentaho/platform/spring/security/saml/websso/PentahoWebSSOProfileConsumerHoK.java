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

import org.opensaml.common.SAMLException;
import org.opensaml.saml2.core.Assertion;
import org.opensaml.saml2.core.AuthnRequest;
import org.opensaml.xml.encryption.DecryptionException;
import org.opensaml.xml.security.SecurityException;
import org.opensaml.xml.signature.Signature;
import org.opensaml.xml.validation.ValidationException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.saml.context.SAMLMessageContext;
import org.springframework.security.saml.websso.WebSSOProfileConsumerHoKImpl;

/**
 * Holder-of-Key Web SSO assertion consumer that always requires signed assertions and rejects replayed ones.
 *
 * @see SamlAssertionValidator
 */
public class PentahoWebSSOProfileConsumerHoK extends WebSSOProfileConsumerHoKImpl {

  private SamlAssertionValidator assertionValidator = new SamlAssertionValidator();

  @Override
  protected void verifyAssertionSignature( Signature signature, SAMLMessageContext context )
    throws SAMLException, SecurityException, ValidationException {
    assertionValidator.verifySigned( signature, context );
    super.verifyAssertionSignature( signature, context );
  }

  @Override
  protected void verifyAssertion( Assertion assertion, AuthnRequest request, SAMLMessageContext context )
    throws AuthenticationException, SAMLException, SecurityException, ValidationException, DecryptionException {
    super.verifyAssertion( assertion, request, context );
    assertionValidator.verifyNotReplayed( assertion, (long) getMaxAssertionTime() + getResponseSkew() );
  }

  public SamlAssertionValidator getAssertionValidator() {
    return assertionValidator;
  }

  public void setAssertionValidator( SamlAssertionValidator assertionValidator ) {
    this.assertionValidator = assertionValidator;
  }
}
