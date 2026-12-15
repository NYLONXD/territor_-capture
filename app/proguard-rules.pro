# Project-specific R8 rules.
# Compose, Lifecycle, DataStore and Firebase ship their own consumer rules, and the game uses
# no reflection.

# Credential Manager finds its Google Play services provider by reflection (Android 13 and older).
# Rule from the Credential Manager integration guide.
-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** {
  *;
}
