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
package org.pentaho.platform.spring.security.saml.resources;

import org.junit.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.FileSystemResource;

import java.util.Collections;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class KeystoreResourceFactoryTest {

  private static KeystoreResourceFactory factoryWithFallback( String fallback ) {
    return new KeystoreResourceFactory(
      Collections.singletonMap( ClassPathResource.class.getName(), "" ), fallback );
  }

  @Test
  public void bundledKeystoreIsDetectedWhateverTheConfiguredFallback() {
    KeystoreResourceFactory factory = factoryWithFallback( "/my/private-keystore.jks" );

    assertTrue( factory.isBundledKeystore( new ClassPathResource( "/security/keystore.jks" ) ) );
    assertTrue( factory.isBundledKeystore( new ClassPathResource( "security/keystore.jks" ) ) );
  }

  @Test
  public void privateKeystoreConfiguredAsFallbackIsNotReportedAsBundled() {
    KeystoreResourceFactory factory = factoryWithFallback( "/my/private-keystore.jks" );

    assertFalse( factory.isBundledKeystore( new ClassPathResource( "/my/private-keystore.jks" ) ) );
  }

  @Test
  public void keystoreOutsideTheClasspathIsNotReportedAsBundled() {
    KeystoreResourceFactory factory = factoryWithFallback( "/security/keystore.jks" );

    assertFalse( factory.isBundledKeystore( new FileSystemResource( "/opt/pentaho/security/keystore.jks" ) ) );
  }
}
