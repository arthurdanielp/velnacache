# Security policy

Security fixes target the latest 0.x release. Use [private vulnerability reporting](https://github.com/arthurdanielp/velnacache/security/advisories/new) to contact the maintainer.

Include affected versions, JVM, configuration, impact and minimal reproduction steps with synthetic data. Keep credentials and personal data out of reports. Please coordinate disclosure privately until a fix or mitigation is available.

The cache retains object references. Expiry controls visibility and does not securely erase memory. Bound the size of individual objects and use trusted keys with stable equality.
