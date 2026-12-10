# #0001 The combined advanced component snapshot check failed on native Paper 26.3 and 26.4. Inspect serialized profile properties and native restore equality.

- 2026-12-10T10:33:03Z `issue`: The combined advanced component snapshot check failed on native Paper 26.3 and 26.4. Inspect serialized profile properties and native restore equality. [verification/consumer/src/main/java/verification/Probe.java]
- 2026-12-10T10:33:45Z `attempt`: Compare the detached SNBT before and after restore separately from ItemStack.equals and assert that the texture survives. Paper 26.4 preserves identical full native data. (worked)
- 2026-12-10T10:33:48Z `fix`: The fixture now checks native SNBT equality plus texture retention for profile items. Paper 26.4 build 58 passed; ItemStack.equals is not a reliable fidelity check for that combined profile item.
