# AC map: US-006 and US-008 to acceptance tests

Test classes are in `src/test/java/com/example/backend/acceptance/`. Abbreviations:
`List` = `ListPeopleAcceptanceTest`, `Get` = `GetPersonAcceptanceTest`, `Create` = `CreatePersonAcceptanceTest`,
`Update` = `UpdatePersonAcceptanceTest`, `Valid` = `PersonValidationAcceptanceTest`.
In `Valid`, every test runs for both `POST /people` (`CREATE`) and `PUT /people/{id}` (`UPDATE`).

Result: **28 of 28** backend ACs covered (US-006: 9/9, US-008: 19/19). No AC is untestable at backend level;
the UI-only items of both stories are listed at the end.

## US-006

| AC | Test method(s) |
| --- | --- |
| US-006/AC-01 | `List.shouldListEveryPersonWithExactlyTheContractFields`, `List.shouldReturnTheWholeCatalogueWithoutPagination` |
| US-006/AC-02 | `List.shouldOrderUppercaseBeforeLowercaseBySurname`, `List.shouldNotApplyLocaleCollationToAccentedSurnames`, `List.shouldOrderSupplementaryCharactersAfterHighBmpCharacters`, `List.shouldOrderShorterPrefixSurnameFirst`, `List.shouldOrderByNameWhenSurnamesAreEqual`, `List.shouldOrderBySurnameBeforeName`, `List.shouldOrderByNumericIdWhenSurnameAndNameAreEqual` |
| US-006/AC-03 | `List.shouldReturnEmptyArrayWhenNoPeopleExist` |
| US-006/AC-04 | `List.shouldReturnKnownDateOfDeathAsIsoDate` |
| US-006/AC-05 | `List.shouldReturnUnknownDateOfDeathAsExplicitNull` |
| US-006/AC-06 | `List.shouldListForAdminWithTheSameContentAsRegistered` |
| US-006/AC-07 | `List.shouldRejectAnonymousList` |
| US-006/AC-08 | `List.shouldRejectListForUnrelatedRole`, `List.shouldRejectListForSessionWithoutRoles` |
| US-006/AC-09 | `List.shouldReturnTheSamePersonByIdAsInTheList` |

Notes:
- AC-01 "no pagination, filter or search parameters" is tested as "105 people are all returned from a bare `GET /people`".
  The suite does not send unknown query parameters (the contract does not define how extras are treated).
- AC-02 `id` numeric order is checked with 12 people sharing surname and name; it distinguishes numeric from text order
  only if the generated ids cross a digit boundary (see README, assumption 7).

## US-008

| AC | Test method(s) |
| --- | --- |
| US-008/AC-01 | `Get.shouldReturnPersonWithDateOfDeathForRegistered`, `Get.shouldReturnPersonWithNullDateOfDeathForRegistered` |
| US-008/AC-02 | `Get.shouldReturnSamePersonForAdminAsForRegistered` |
| US-008/AC-03 | `Get.shouldReturnNotFoundForUnknownIdAsRegistered` (ids 999999, 0, -1, 9223372036854775807), `Get.shouldReturnNotFoundForUnknownIdAsAdmin` |
| US-008/AC-04 | `Get.shouldRejectAnonymousGet`, `Get.shouldRejectAnonymousGetOfUnknownIdWith401`, `Create.shouldRejectAnonymousPostAndCreateNothing`, `Create.shouldCheckAuthenticationBeforeBodyValidationOnPost`, `Update.shouldRejectAnonymousPutAndChangeNothing`, `Update.shouldCheckAuthenticationBeforeExistenceAndValidationOnPut` |
| US-008/AC-05 | `Get.shouldRejectGetForUnrelatedRole`, `Get.shouldRejectGetForSessionWithoutRolesBeforeExistenceCheck` |
| US-008/AC-06 | `Create.shouldRejectPostForRegisteredAndCreateNothing`, `Create.shouldRejectPostForUnrelatedRoleAndForNoRole`, `Create.shouldCheckAuthorizationBeforeBodyValidationOnPost`, `Update.shouldRejectPutForRegisteredAndChangeNothing`, `Update.shouldRejectPutForUnrelatedRoleAndForNoRole`, `Update.shouldCheckAuthorizationBeforeValidationIdAndExistenceOnPut` |
| US-008/AC-07 | `Create.shouldCreatePersonWithLocationAndBody`, `Create.shouldReadBackTheCreatedPerson`, `Create.shouldReturnLocationThatResolvesToTheCreatedPerson`, `Create.shouldStoreUnicodeTextAsSent`, `Create.shouldIgnoreIdInCreateBody`, `Create.shouldListTheCreatedPerson` |
| US-008/AC-08 | `Create.shouldCreatePersonWithUnknownDateOfDeath` (omitted, null) |
| US-008/AC-09 | `Update.shouldReplaceAllFieldsKeepingTheId`, `Update.shouldReadBackTheUpdatedPersonWithoutCreatingAnother`, `Update.shouldClearDateOfDeathWhenOmittedOrNull` (omitted, null), `Update.shouldSetDateOfDeathPreviouslyUnknown`, `Update.shouldIgnoreIdInUpdateBody`, `Update.shouldNotChangeOtherPeople` |
| US-008/AC-10 | `Update.shouldReturnNotFoundOnPutOfUnknownIdAndCreateNothing`, `Update.shouldReturnNotFoundOnPutOfMaxInt64Id`, `Update.shouldNotChangeExistingPeopleOnPutOfUnknownId` |
| US-008/AC-11 | `Valid.shouldRejectMissingNullOrBlankText` (name, surname x missing, null, empty, blank), `Update.shouldValidateBodyBeforeExistenceOnPut` (400 before 404) |
| US-008/AC-12 | `Valid.shouldRejectTextOf51CodePoints`, `Valid.shouldAcceptTextOfExactly50CodePoints` (name, surname x ASCII, accented 2-byte, supplementary-plane characters x escaped and raw UTF-8) |
| US-008/AC-13 | `Valid.shouldRejectMissingOrNullDateOfBirth`, `Valid.shouldRejectStringThatIsNotAnIsoDate` (dateOfBirth and dateOfDeath x 8 invalid strings) |
| US-008/AC-14 | `Valid.shouldRejectBirthDateTodayOrLater` (today, tomorrow, 2999-12-31), `Valid.shouldAcceptBirthDateYesterday`, `Valid.shouldRejectBirthDateOfServerDateJustBeforeUtcMidnight`, `Valid.shouldAcceptPreviousServerDateAtUtcMidnight` |
| US-008/AC-15 | `Valid.shouldRejectBirthAfterDeath`, `Valid.shouldAcceptBirthEqualToDeath`, `Valid.shouldSkipBirthDeathComparisonWhenDeathIsOmittedOrNull`, `Valid.shouldSkipComparisonWhenDeathIsInvalid`, `Valid.shouldSkipComparisonWhenBirthIsInvalid`, `Valid.shouldSkipComparisonWhenBirthIsMissing` |
| US-008/AC-16 | `Valid.shouldReportEveryInvalidFieldInFixedOrderRegardlessOfBodyOrder`, `Valid.shouldReportRequiredTooLongAndBirthAfterDeathTogether`, `Valid.shouldOrderNameBeforeSurname`, `Valid.shouldReportOnlyTheFirstFailingCheckPerField`, `Valid.shouldReturnCodesOnlyInTheErrorBody` |
| US-008/AC-17 | `Create.shouldAllowDuplicatePeople` |
| US-008/AC-18 | `Valid.shouldRejectUnreadableJson`, `Valid.shouldRejectWrongJsonTypeForAnyField` (4 fields x number, decimal, boolean, object, array), `Valid.shouldReportMalformedRatherThanFieldErrorsWhenATypeIsWrong` |
| US-008/AC-19 | `Get.shouldRejectMalformedIdOnGetAsRegistered`, `Get.shouldRejectMalformedIdOnGetAsAdmin`, `Get.shouldCheckAuthenticationBeforeMalformedIdOnGet`, `Get.shouldCheckAuthorizationBeforeMalformedIdOnGet`, `Update.shouldRejectMalformedIdOnPut`, `Update.shouldCheckMalformedIdBeforeBodyValidationOnPut`; the 401/403 order on PUT is in `Update.shouldCheckAuthenticationBeforeExistenceAndValidationOnPut` and `Update.shouldCheckAuthorizationBeforeValidationIdAndExistenceOnPut` |

Notes:
- AC-04 and AC-06 "no data changes": proved by comparing the `GET /people` body before and after, or an empty list after `POST`.
- AC-11 whitespace-only `"   "` is treated as blank (US-008 open-question assumption); see README for what is not tested.
- AC-13 does not cover the empty string for a date (the contract does not say whether it is `REQUIRED` or `INVALID_FORMAT`).
- AC-14 "today" is the clock fixed at `2026-12-03T10:00:00Z` (A-1); two tests move the clock to check the UTC date boundary.
- AC-16 "at most one entry per field" is checked by exact `containsExactly` on the full `field:CODE` list, including one case
  where a birth date fails two checks (future date and after death date) and only the first is reported.
- AC-18 "no `fieldErrors`" is asserted on every malformed case (`$.fieldErrors` must not exist).
- AC-19 ids: `abc`, `1.5`, `9223372036854775808`, `-9223372036854775809`; the valid extreme `9223372036854775807` is
  expected to give `404` (AC-03, AC-10).

## Not testable at backend level (from the stories' "Out of backend scope")

These have no backend AC and no test, by design:

| Story | Item | Reason |
| --- | --- | --- |
| US-006 | Table rendering, date display format, the "unknown death date" display | presentation only |
| US-006 | Name link to PersonDetails, Add Person control visibility, navigation | UI behaviour; server-side write authorization is covered by US-008/AC-04 and AC-06 |
| US-006 | Loading, empty-result and fetch-error presentation | UI only (the API empty result is US-006/AC-03) |
| US-008 | Field presentation, enabled/disabled inputs, Save visibility | UI only; the server refusal is US-008/AC-06 |
| US-008 | Code-to-message mapping, "Person Updated Successfully", Back, unsaved-change navigation | frontend only |
| US-008 | Client-side validation before save | the backend rules are tested directly (AC-11 to AC-15) |

## Extra behaviours covered beyond a literal AC (all from the frozen contract)

| Behaviour | Test | Source |
| --- | --- | --- |
| Unknown property `id` ignored on `POST` and `PUT` | `Create.shouldIgnoreIdInCreateBody`, `Update.shouldIgnoreIdInUpdateBody` | `PersonInput` description |
| Check order 401, 403, 400, 404 on `PUT` | `Update.shouldCheckAuthenticationBeforeExistenceAndValidationOnPut`, `Update.shouldCheckAuthorizationBeforeValidationIdAndExistenceOnPut`, `Update.shouldValidateBodyBeforeExistenceOnPut` | `updatePerson` description, US-008 header |
| `Location` header is relative `/people/{id}` | `Create.shouldCreatePersonWithLocationAndBody` | `createPerson` response header |
