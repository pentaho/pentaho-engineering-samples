# pentaho-saml-sample #
Pentaho SAML Authentication Sample

#### Pre-requisites for building the project:
* Maven, version 3+
* Java JDK 1.8
* This [settings.xml](https://bintray.com/pentaho/public-maven/download_file?file_path=settings.xml) in your <user-home>/.m2 directory
	

#### Building it

At the root of the project, type

```
$ mvn clean package
```


This will build, unit test, and package the whole project (all of the sub-modules). The resulting pentaho-saml-sample-<BUILD-VERSION>
artifact will be generated in: ```./pentaho-saml-assembly/target```

#### Security settings

The behaviour below is enforced by the plugin; the related settings live in `pentaho.saml.cfg`:

* The SAML Response or Assertion sent by the IdP must be signed, whatever the `WantAssertionsSigned` flag of the SP metadata. Make sure your IdP signs them.
* Each Assertion can be used only once (tracked in memory, per server node).
* `saml.valid.response.interval.in.secs` (default `120`) is the clock skew tolerated on SAML time checks. Keep it small.
* `saml.idp.unsolicited.response.enabled` (default `false`): set to `true` only when using IdP-initiated SSO.
* `saml.reserved.usernames` (default `admin,system,super,pentahoRepoAdmin`): local accounts that cannot be logged into through SAML, whether named directly by the NameID or resolved from it (aliases, tenant-qualified names).
* Local accounts that are disabled, locked or expired cannot log in through SAML.
* The keystore bundled in the jar (`/security/keystore.jks`) is the public spring-security-saml sample keystore. Use your own keystore (`saml.keystore.*`) for any real deployment; the plugin logs an error while the bundled one is in use.
