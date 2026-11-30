-- Fee recalculation for one permit: the values THE.LEXIS.SET_FIL_CALULATED_VALUES writes.
-- Generated from the procedure source. Its rows must stay identical to the procedure's cursor.
-- Every bind is the permit number.
WITH scope AS (
  SELECT epd.export_permit_detail_number AS permit_number
  FROM THE.EXPORT_PERMIT_DETAIL epd
  WHERE epd.export_permit_detail_number = ?
),
all_tables AS (
  SELECT

    /*+ materialize */
    DISTINCT epd.export_permit_detail_number,
    epd.application_date,
    ep.application_number,
    epd.export_growth_type_code,
    ep.package_number,
    esd.export_scale_detail_id,
    esd.export_species_code,
    esd.export_grade_code,
    esd.species_grade_volume,
    epd.org_unit_no,
    ela.effective_date,
    ela.average_market_price,
    ha.timber_mark,
    brm.timber_mark as rp_timber_mark,
    ha.forest_file_id,
    pfu.file_type_code,
    tm.mark_issue_date,
    hva.issue_date,
    astm.ecas_id,
    ads.cutting_permit_id,
    ads.appraisal_status_code,
    ads.appraisal_category_code,
    adsc.appraisal_method_code,
    naw.worksheet_reference_type_code,
    aw.appraised_worksheet_id,
    asr.appraised_stumpage_rate_id,
    asr.stumpage_rate_effective_date,
    srs.subtotal_value,
    srs.stumpage_rte_subtotal_typ_code,
    hs.tender_opening_dt,
    hva.expiry_date,
    hva.extend_date,
    aso.SPECIFIED_OPERATING_RATE as frz
  FROM
    THE.export_permit_detail epd
    INNER JOIN THE.export_scale_detail esd ON esd.export_permit_detail_number = epd.export_permit_detail_number
    INNER JOIN THE.export_package ep ON esd.package_number = ep.package_number
    LEFT OUTER JOIN THE.export_log_amv ela ON ela.export_species_code = esd.export_species_code
    AND ela.export_grade_code = esd.export_grade_code
    AND ela.export_growth_type_code = epd.export_growth_type_code
    --AND trunc(epd.APPLICATION_DATE, 'MONTH') = ELA.EFFECTIVE_DATE
    and  (SELECT MAX(ELA.EFFECTIVE_DATE)
    FROM THE.EXPORT_LOG_AMV ELA
    WHERE ELA.EFFECTIVE_DATE <= epd.APPLICATION_DATE
    AND ELA.EXPORT_SPECIES_CODE = esd.export_species_code
    AND ELA.EXPORT_GRADE_CODE = esd.export_grade_code
    AND ELA.EXPORT_GROWTH_TYPE_CODE = epd.export_growth_type_code ) = ELA.EFFECTIVE_DATE
    AND not ELA.EFFECTIVE_DATE > trunc(epd.APPLICATION_DATE, 'MONTH')
    INNER JOIN THE.hauling_authority ha ON ha.timber_mark = esd.timber_mark
    LEFT OUTER JOIN THE.harvesting_hauling_xref hhx ON hhx.timber_mark = ha.timber_mark
    LEFT OUTER JOIN THE.harvesting_authority hva ON hva.forest_file_id = ha.forest_file_id
    AND hva.hva_skey = hhx.hva_skey
    LEFT OUTER JOIN THE.prov_forest_use pfu ON pfu.forest_file_id = ha.forest_file_id
    LEFT OUTER JOIN THE.timber_mark tm ON tm.timber_mark = ha.timber_mark
    AND tm.forest_file_id = ha.forest_file_id
    LEFT OUTER JOIN THE.blanket_road_mark brm ON brm.timber_mark = ha.timber_mark
    AND brm.forest_file_id = ha.forest_file_id
    LEFT OUTER JOIN THE.ads_submitted_timber_mark astm ON astm.timber_mark = ha.timber_mark
    LEFT OUTER JOIN THE.harvest_sale hs ON hs.forest_file_id = pfu.forest_file_id
    LEFT OUTER JOIN THE.appraisal_data_submission ads ON ads.ecas_id = astm.ecas_id
    LEFT OUTER JOIN THE.appraisal_data_submission_ctrl adsc ON adsc.ecas_id = ads.ecas_id
    LEFT OUTER JOIN THE.appraised_worksheet aw ON aw.ecas_id = adsc.ecas_id
    LEFT OUTER JOIN THE.appraised_stumpage_rate asr ON asr.appraised_worksheet_id = aw.appraised_worksheet_id
    LEFT OUTER JOIN THE.stumpage_rate_subtotal srs ON srs.appraised_stumpage_rate_id = asr.appraised_stumpage_rate_id
    LEFT OUTER JOIN THE.non_appraised_worksheet naw ON naw.timber_mark = ha.timber_mark
    LEFT OUTER JOIN THE.ADS_SPECIFIED_OPERATION aso on ads.ecas_id = aso.ecas_id
    AND aso.SPECIFIED_OPERATIONS_PHS_CODE = 'ADM'
    AND aso.SPECIFIED_OPERATIONS_CODE = 'FRZ' -- NEEDED FOR DATA CONSISTENCY, BUT MAY REMOVE RESULTS
    -- AND narc.scale_grade_code = s.export_grade_code
  WHERE
    epd.export_permit_detail_number = ?
),
ewb_chain AS (
  -- The 7-table appraisal chain that each FIL table re-joined, read once for the permit's lines.
  SELECT /*+ materialize */
    esd.export_scale_detail_id,
    esd.timber_mark,
    esd.export_species_code,
    esd.export_grade_code,
    srs.subtotal_value,
    aso.specified_operating_rate,
    asr.stumpage_rate_effective_date,
    ads.appraisal_category_code
  FROM
    THE.export_scale_detail esd
    LEFT OUTER JOIN THE.ads_submitted_timber_mark astm ON astm.timber_mark = esd.timber_mark
    LEFT OUTER JOIN THE.appraisal_data_submission ads ON ads.ecas_id = astm.ecas_id
    LEFT OUTER JOIN THE.appraisal_data_submission_ctrl adsc ON adsc.ecas_id = ads.ecas_id
    LEFT OUTER JOIN THE.appraised_worksheet aw ON aw.ecas_id = adsc.ecas_id
    LEFT OUTER JOIN THE.appraised_stumpage_rate asr ON asr.appraised_worksheet_id = aw.appraised_worksheet_id
    LEFT OUTER JOIN THE.stumpage_rate_subtotal srs ON srs.appraised_stumpage_rate_id = asr.appraised_stumpage_rate_id
    LEFT OUTER JOIN THE.ADS_SPECIFIED_OPERATION aso on ads.ecas_id = aso.ecas_id
    AND aso.SPECIFIED_OPERATIONS_PHS_CODE = 'ADM'
    AND aso.SPECIFIED_OPERATIONS_CODE = 'FRZ'
  WHERE
    esd.EXPORT_PERMIT_DETAIL_NUMBER = ?
    and srs.STUMPAGE_RTE_SUBTOTAL_TYP_CODE = 'EWB'
),
filc1 AS (
  SELECT
    a.export_scale_detail_id,
    a.pctg,
    a.subtotal_value,
    a.stumpage_rate_effective_date
  FROM
    (
      SELECT
        esd.export_scale_detail_id,
        esd.timber_mark,
        esd.export_species_code,
        esd.export_grade_code,
        esd.subtotal_value,
        (
          -- FIL %
          CASE WHEN esd.export_grade_code = 'Z' THEN 'N/A' WHEN REGEXP_LIKE(
            esd.export_species_code, '^(FI|CE|CY)$'
          ) THEN '15' WHEN REGEXP_LIKE(
            esd.export_species_code, '^(HE|BA|SP|WH|LO|YE|UU|WB)$'
          ) THEN CASE WHEN esd.subtotal_value BETWEEN 0
          AND 30.49 THEN '10' WHEN esd.subtotal_value BETWEEN 30.50
          AND 31.49 THEN '11' WHEN esd.subtotal_value BETWEEN 31.50
          AND 32.49 THEN '12' WHEN esd.subtotal_value BETWEEN 32.50
          AND 33.49 THEN '13' WHEN esd.subtotal_value BETWEEN 33.50
          AND 34.49 THEN '14' WHEN esd.subtotal_value BETWEEN 34.50
          AND 35.49 THEN '15' WHEN esd.subtotal_value BETWEEN 35.50
          AND 36.49 THEN '16' WHEN esd.subtotal_value BETWEEN 36.50
          AND 37.49 THEN '17' WHEN esd.subtotal_value BETWEEN 37.50
          AND 38.49 THEN '18' WHEN esd.subtotal_value BETWEEN 38.50
          AND 39.49 THEN '19' WHEN esd.subtotal_value BETWEEN 39.50
          AND 40.49 THEN '20' WHEN esd.subtotal_value BETWEEN 40.50
          AND 41.49 THEN '21' WHEN esd.subtotal_value BETWEEN 41.50
          AND 42.49 THEN '22' WHEN esd.subtotal_value BETWEEN 42.50
          AND 43.49 THEN '23' WHEN esd.subtotal_value BETWEEN 43.50
          AND 44.49 THEN '24' WHEN esd.subtotal_value BETWEEN 44.50
          AND 45.49 THEN '25' WHEN esd.subtotal_value BETWEEN 45.50
          AND 46.49 THEN '26' WHEN esd.subtotal_value BETWEEN 46.50
          AND 47.49 THEN '27' WHEN esd.subtotal_value BETWEEN 47.50
          AND 48.49 THEN '28' WHEN esd.subtotal_value BETWEEN 48.50
          AND 49.49 THEN '29' WHEN esd.subtotal_value BETWEEN 49.50
          AND 50.49 THEN '30' WHEN esd.subtotal_value BETWEEN 50.50
          AND 51.49 THEN '31' WHEN esd.subtotal_value BETWEEN 51.50
          AND 52.49 THEN '32' WHEN esd.subtotal_value BETWEEN 52.50
          AND 53.49 THEN '33' WHEN esd.subtotal_value BETWEEN 53.50
          AND 54.49 THEN '34' WHEN esd.subtotal_value BETWEEN 54.50
          AND 55.49 THEN '35' WHEN esd.subtotal_value BETWEEN 55.50
          AND 56.49 THEN '36' WHEN esd.subtotal_value BETWEEN 56.50
          AND 57.49 THEN '37' WHEN esd.subtotal_value BETWEEN 57.50
          AND 58.49 THEN '38' WHEN esd.subtotal_value BETWEEN 58.50
          AND 59.49 THEN '39' WHEN esd.subtotal_value BETWEEN 59.50
          AND 60.49 THEN '40' WHEN esd.subtotal_value BETWEEN 60.50
          AND 61.49 THEN '41' WHEN esd.subtotal_value BETWEEN 61.50
          AND 62.49 THEN '42' WHEN esd.subtotal_value BETWEEN 62.50
          AND 63.49 THEN '43' WHEN esd.subtotal_value BETWEEN 63.50
          AND 64.49 THEN '44' WHEN esd.subtotal_value BETWEEN 64.50
          AND 65.49 THEN '45' WHEN esd.subtotal_value BETWEEN 65.50
          AND 66.49 THEN '46' WHEN esd.subtotal_value BETWEEN 66.50
          AND 67.49 THEN '47' WHEN esd.subtotal_value BETWEEN 67.50
          AND 68.49 THEN '48' WHEN esd.subtotal_value BETWEEN 68.50
          AND 69.49 THEN '49' WHEN esd.subtotal_value BETWEEN 69.50
          AND 1000 THEN '50' ELSE 'ERR' END WHEN REGEXP_LIKE(
            esd.export_species_code, '^(AL|AR|AS|BI|CO|MA)$'
          ) THEN 'N/A' ELSE 'ERR' END
        ) AS pctg,
        esd.stumpage_rate_effective_date,
        ROW_NUMBER() OVER(
          PARTITION BY esd.export_scale_detail_id,
          esd.timber_mark,
          esd.export_species_code,
          esd.export_grade_code
          ORDER BY
            esd.stumpage_rate_effective_date
        ) row_num
      FROM
        ewb_chain esd
      WHERE
        1 = 1
    ) a
  WHERE
    nvl(row_num, 1) = 1
),
filc2 AS (
  SELECT
    a.export_scale_detail_id,
    a.pctg,
    a.subtotal_value,
    a.stumpage_rate_effective_date
  FROM
    (
      SELECT
        esd.export_scale_detail_id,
        esd.timber_mark,
        esd.export_species_code,
        esd.export_grade_code,
        esd.subtotal_value,
        (
          -- FIL %
          CASE WHEN esd.export_grade_code = 'Z' THEN 'N/A' WHEN REGEXP_LIKE(
            esd.export_species_code, '^(FI|CE|CY)$'
          ) THEN '15' WHEN REGEXP_LIKE(
            esd.export_species_code, '^(HE|BA|SP|WH|LO|YE|UU|WB)$'
          ) THEN CASE WHEN esd.subtotal_value BETWEEN 0
          AND 30.49 THEN '10' WHEN esd.subtotal_value BETWEEN 30.50
          AND 31.49 THEN '11' WHEN esd.subtotal_value BETWEEN 31.50
          AND 32.49 THEN '12' WHEN esd.subtotal_value BETWEEN 32.50
          AND 33.49 THEN '13' WHEN esd.subtotal_value BETWEEN 33.50
          AND 34.49 THEN '14' WHEN esd.subtotal_value BETWEEN 34.50
          AND 35.49 THEN '15' WHEN esd.subtotal_value BETWEEN 35.50
          AND 36.49 THEN '16' WHEN esd.subtotal_value BETWEEN 36.50
          AND 37.49 THEN '17' WHEN esd.subtotal_value BETWEEN 37.50
          AND 38.49 THEN '18' WHEN esd.subtotal_value BETWEEN 38.50
          AND 39.49 THEN '19' WHEN esd.subtotal_value BETWEEN 39.50
          AND 40.49 THEN '20' WHEN esd.subtotal_value BETWEEN 40.50
          AND 41.49 THEN '21' WHEN esd.subtotal_value BETWEEN 41.50
          AND 42.49 THEN '22' WHEN esd.subtotal_value BETWEEN 42.50
          AND 43.49 THEN '23' WHEN esd.subtotal_value BETWEEN 43.50
          AND 44.49 THEN '24' WHEN esd.subtotal_value BETWEEN 44.50
          AND 45.49 THEN '25' WHEN esd.subtotal_value BETWEEN 45.50
          AND 46.49 THEN '26' WHEN esd.subtotal_value BETWEEN 46.50
          AND 47.49 THEN '27' WHEN esd.subtotal_value BETWEEN 47.50
          AND 48.49 THEN '28' WHEN esd.subtotal_value BETWEEN 48.50
          AND 49.49 THEN '29' WHEN esd.subtotal_value BETWEEN 49.50
          AND 50.49 THEN '30' WHEN esd.subtotal_value BETWEEN 50.50
          AND 51.49 THEN '31' WHEN esd.subtotal_value BETWEEN 51.50
          AND 52.49 THEN '32' WHEN esd.subtotal_value BETWEEN 52.50
          AND 53.49 THEN '33' WHEN esd.subtotal_value BETWEEN 53.50
          AND 54.49 THEN '34' WHEN esd.subtotal_value BETWEEN 54.50
          AND 1000 THEN '35' ELSE 'ERR' END WHEN REGEXP_LIKE(
            esd.export_species_code, '^(AL|AR|AS|BI|CO|MA)$'
          ) THEN 'N/A' ELSE 'ERR' END
        ) AS pctg,
        esd.stumpage_rate_effective_date,
        ROW_NUMBER() OVER(
          PARTITION BY esd.export_scale_detail_id,
          esd.timber_mark,
          esd.export_species_code,
          esd.export_grade_code
          ORDER BY
            esd.stumpage_rate_effective_date
        ) row_num
      FROM
        ewb_chain esd
      WHERE
        1 = 1
    ) a
  WHERE
    nvl(row_num, 1) = 1
),
filc3 AS (
  SELECT
    a.export_scale_detail_id,
    a.pctg,
    a.subtotal_value,
    a.stumpage_rate_effective_date
  FROM
    (
      SELECT
        esd.export_scale_detail_id,
        esd.timber_mark,
        esd.export_species_code,
        esd.export_grade_code,
        esd.subtotal_value,
        (
          -- FIL %
          CASE WHEN esd.export_grade_code = 'Z' THEN 'N/A' WHEN REGEXP_LIKE(
            esd.export_species_code, '^(FI|CE|CY)$'
          ) THEN '15' WHEN REGEXP_LIKE(
            esd.export_species_code, '^(HE|BA|SP|WH|LO|YE|UU|WB)$'
          ) THEN CASE WHEN esd.subtotal_value BETWEEN 0
          AND 40.49 THEN '10' WHEN esd.subtotal_value BETWEEN 40.50
          AND 41.49 THEN '11' WHEN esd.subtotal_value BETWEEN 41.50
          AND 42.49 THEN '12' WHEN esd.subtotal_value BETWEEN 42.50
          AND 43.49 THEN '13' WHEN esd.subtotal_value BETWEEN 43.50
          AND 44.49 THEN '14' WHEN esd.subtotal_value BETWEEN 44.50
          AND 45.49 THEN '15' WHEN esd.subtotal_value BETWEEN 45.50
          AND 46.49 THEN '16' WHEN esd.subtotal_value BETWEEN 46.50
          AND 47.49 THEN '17' WHEN esd.subtotal_value BETWEEN 47.50
          AND 48.49 THEN '18' WHEN esd.subtotal_value BETWEEN 48.50
          AND 49.49 THEN '19' WHEN esd.subtotal_value BETWEEN 49.50
          AND 50.49 THEN '20' WHEN esd.subtotal_value BETWEEN 50.50
          AND 51.49 THEN '21' WHEN esd.subtotal_value BETWEEN 51.50
          AND 52.49 THEN '22' WHEN esd.subtotal_value BETWEEN 52.50
          AND 53.49 THEN '23' WHEN esd.subtotal_value BETWEEN 53.50
          AND 54.49 THEN '24' WHEN esd.subtotal_value BETWEEN 54.50
          AND 55.49 THEN '25' WHEN esd.subtotal_value BETWEEN 55.50
          AND 56.49 THEN '26' WHEN esd.subtotal_value BETWEEN 56.50
          AND 57.49 THEN '27' WHEN esd.subtotal_value BETWEEN 57.50
          AND 58.49 THEN '28' WHEN esd.subtotal_value BETWEEN 58.50
          AND 59.49 THEN '29' WHEN esd.subtotal_value BETWEEN 59.50
          AND 60.49 THEN '30' WHEN esd.subtotal_value BETWEEN 60.50
          AND 61.49 THEN '31' WHEN esd.subtotal_value BETWEEN 61.50
          AND 62.49 THEN '32' WHEN esd.subtotal_value BETWEEN 62.50
          AND 63.49 THEN '33' WHEN esd.subtotal_value BETWEEN 63.50
          AND 64.49 THEN '34' WHEN esd.subtotal_value BETWEEN 64.50
          AND 1000 THEN '35' ELSE 'ERR' END WHEN REGEXP_LIKE(
            esd.export_species_code, '^(AL|AR|AS|BI|CO|MA)$'
          ) THEN 'N/A' ELSE 'ERR' END
        ) AS pctg,
        esd.stumpage_rate_effective_date,
        ROW_NUMBER() OVER(
          PARTITION BY esd.export_scale_detail_id,
          esd.timber_mark,
          esd.export_species_code,
          esd.export_grade_code
          ORDER BY
            esd.stumpage_rate_effective_date
        ) row_num
      FROM
        ewb_chain esd
      WHERE
        1 = 1
    ) a
  WHERE
    nvl(row_num, 1) = 1
),
filc4 AS (
  SELECT
    a.export_scale_detail_id,
    a.pctg,
    a.subtotal_value,
    a.stumpage_rate_effective_date
  FROM
    (
      SELECT
        esd.export_scale_detail_id,
        esd.timber_mark,
        esd.export_species_code,
        esd.export_grade_code,
        (
          esd.subtotal_value - NVL(esd.specified_operating_rate, 0)
        ) as subtotal_value,
        (
          -- FIL %
          CASE WHEN esd.export_grade_code = 'Z' THEN 'N/A' WHEN REGEXP_LIKE(
            esd.export_species_code, '^(FI|CE|CY)$'
          ) THEN '15' WHEN REGEXP_LIKE(
            esd.export_species_code, '^(HE|BA|SP|WH|LO|YE|UU|WB)$'
          ) THEN CASE WHEN (
            esd.subtotal_value - NVL(esd.specified_operating_rate, 0)
          ) BETWEEN 0
          AND 40.49 THEN '10' WHEN (
            esd.subtotal_value - NVL(esd.specified_operating_rate, 0)
          ) BETWEEN 40.50
          AND 41.49 THEN '11' WHEN (
            esd.subtotal_value - NVL(esd.specified_operating_rate, 0)
          ) BETWEEN 41.50
          AND 42.49 THEN '12' WHEN (
            esd.subtotal_value - NVL(esd.specified_operating_rate, 0)
          ) BETWEEN 42.50
          AND 43.49 THEN '13' WHEN (
            esd.subtotal_value - NVL(esd.specified_operating_rate, 0)
          ) BETWEEN 43.50
          AND 44.49 THEN '14' WHEN (
            esd.subtotal_value - NVL(esd.specified_operating_rate, 0)
          ) BETWEEN 44.50
          AND 45.49 THEN '15' WHEN (
            esd.subtotal_value - NVL(esd.specified_operating_rate, 0)
          ) BETWEEN 45.50
          AND 46.49 THEN '16' WHEN (
            esd.subtotal_value - NVL(esd.specified_operating_rate, 0)
          ) BETWEEN 46.50
          AND 47.49 THEN '17' WHEN (
            esd.subtotal_value - NVL(esd.specified_operating_rate, 0)
          ) BETWEEN 47.50
          AND 48.49 THEN '18' WHEN (
            esd.subtotal_value - NVL(esd.specified_operating_rate, 0)
          ) BETWEEN 48.50
          AND 49.49 THEN '19' WHEN (
            esd.subtotal_value - NVL(esd.specified_operating_rate, 0)
          ) BETWEEN 49.50
          AND 50.49 THEN '20' WHEN (
            esd.subtotal_value - NVL(esd.specified_operating_rate, 0)
          ) BETWEEN 50.50
          AND 51.49 THEN '21' WHEN (
            esd.subtotal_value - NVL(esd.specified_operating_rate, 0)
          ) BETWEEN 51.50
          AND 52.49 THEN '22' WHEN (
            esd.subtotal_value - NVL(esd.specified_operating_rate, 0)
          ) BETWEEN 52.50
          AND 53.49 THEN '23' WHEN (
            esd.subtotal_value - NVL(esd.specified_operating_rate, 0)
          ) BETWEEN 53.50
          AND 54.49 THEN '24' WHEN (
            esd.subtotal_value - NVL(esd.specified_operating_rate, 0)
          ) BETWEEN 54.50
          AND 55.49 THEN '25' WHEN (
            esd.subtotal_value - NVL(esd.specified_operating_rate, 0)
          ) BETWEEN 55.50
          AND 56.49 THEN '26' WHEN (
            esd.subtotal_value - NVL(esd.specified_operating_rate, 0)
          ) BETWEEN 56.50
          AND 57.49 THEN '27' WHEN (
            esd.subtotal_value - NVL(esd.specified_operating_rate, 0)
          ) BETWEEN 57.50
          AND 58.49 THEN '28' WHEN (
            esd.subtotal_value - NVL(esd.specified_operating_rate, 0)
          ) BETWEEN 58.50
          AND 59.49 THEN '29' WHEN (
            esd.subtotal_value - NVL(esd.specified_operating_rate, 0)
          ) BETWEEN 59.50
          AND 60.49 THEN '30' WHEN (
            esd.subtotal_value - NVL(esd.specified_operating_rate, 0)
          ) BETWEEN 60.50
          AND 61.49 THEN '31' WHEN (
            esd.subtotal_value - NVL(esd.specified_operating_rate, 0)
          ) BETWEEN 61.50
          AND 62.49 THEN '32' WHEN (
            esd.subtotal_value - NVL(esd.specified_operating_rate, 0)
          ) BETWEEN 62.50
          AND 63.49 THEN '33' WHEN (
            esd.subtotal_value - NVL(esd.specified_operating_rate, 0)
          ) BETWEEN 63.50
          AND 64.49 THEN '34' WHEN (
            esd.subtotal_value - NVL(esd.specified_operating_rate, 0)
          ) BETWEEN 64.50
          AND 1000 THEN '35' ELSE 'ERR' END WHEN REGEXP_LIKE(
            esd.export_species_code, '^(AL|AR|AS|BI|CO|MA)$'
          ) THEN 'N/A' ELSE 'ERR' END
        ) AS pctg,
        esd.stumpage_rate_effective_date,
        esd.specified_operating_rate,
        ROW_NUMBER() OVER(
          PARTITION BY esd.export_scale_detail_id,
          esd.timber_mark,
          esd.export_species_code,
          esd.export_grade_code
          ORDER BY
            esd.stumpage_rate_effective_date
        ) row_num
      FROM
        ewb_chain esd
      WHERE
        1 = 1
        and esd.stumpage_rate_effective_date >= TO_DATE('2020-12-15', 'YYYY-MM-DD')
    ) a
  WHERE
    nvl(row_num, 1) = 1
),
filc5 AS (
  SELECT
    a.export_scale_detail_id,
    a.pctg,
    a.subtotal_value,
    a.stumpage_rate_effective_date
  FROM
    (
      SELECT
        esd.export_scale_detail_id,
        esd.timber_mark,
        esd.export_species_code,
        esd.export_grade_code,
        esd.subtotal_value,
        (
          -- FIL %
          CASE WHEN esd.export_grade_code = 'Z' THEN 'N/A' WHEN REGEXP_LIKE(
            esd.export_species_code, '^(FI|CE|CY)$'
          ) THEN '15' WHEN REGEXP_LIKE(
            esd.export_species_code, '^(HE|BA|SP|WH|LO|YE|UU|WB)$'
          ) THEN CASE WHEN esd.subtotal_value BETWEEN 0
          AND 40.49 THEN '10' WHEN esd.subtotal_value BETWEEN 40.50
          AND 41.49 THEN '11' WHEN esd.subtotal_value BETWEEN 41.50
          AND 42.49 THEN '12' WHEN esd.subtotal_value BETWEEN 42.50
          AND 43.49 THEN '13' WHEN esd.subtotal_value BETWEEN 43.50
          AND 44.49 THEN '14' WHEN esd.subtotal_value BETWEEN 44.50
          AND 45.49 THEN '15' WHEN esd.subtotal_value BETWEEN 45.50
          AND 46.49 THEN '16' WHEN esd.subtotal_value BETWEEN 46.50
          AND 47.49 THEN '17' WHEN esd.subtotal_value BETWEEN 47.50
          AND 48.49 THEN '18' WHEN esd.subtotal_value BETWEEN 48.50
          AND 49.49 THEN '19' WHEN esd.subtotal_value BETWEEN 49.50
          AND 50.49 THEN '20' WHEN esd.subtotal_value BETWEEN 50.50
          AND 51.49 THEN '21' WHEN esd.subtotal_value BETWEEN 51.50
          AND 52.49 THEN '22' WHEN esd.subtotal_value BETWEEN 52.50
          AND 53.49 THEN '23' WHEN esd.subtotal_value BETWEEN 53.50
          AND 54.49 THEN '24' WHEN esd.subtotal_value BETWEEN 54.50
          AND 55.49 THEN '25' WHEN esd.subtotal_value BETWEEN 55.50
          AND 56.49 THEN '26' WHEN esd.subtotal_value BETWEEN 56.50
          AND 57.49 THEN '27' WHEN esd.subtotal_value BETWEEN 57.50
          AND 58.49 THEN '28' WHEN esd.subtotal_value BETWEEN 58.50
          AND 59.49 THEN '29' WHEN esd.subtotal_value BETWEEN 59.50
          AND 60.49 THEN '30' WHEN esd.subtotal_value BETWEEN 60.50
          AND 61.49 THEN '31' WHEN esd.subtotal_value BETWEEN 61.50
          AND 62.49 THEN '32' WHEN esd.subtotal_value BETWEEN 62.50
          AND 63.49 THEN '33' WHEN esd.subtotal_value BETWEEN 63.50
          AND 64.49 THEN '34' WHEN esd.subtotal_value BETWEEN 64.50
          AND 1000 THEN '35' ELSE 'ERR' END WHEN REGEXP_LIKE(
            esd.export_species_code, '^(AL|AR|AS|BI|CO|MA)$'
          ) THEN 'N/A' ELSE 'ERR' END
        ) AS pctg,
        esd.stumpage_rate_effective_date,
        ROW_NUMBER() OVER(
          PARTITION BY esd.export_scale_detail_id,
          esd.timber_mark,
          esd.export_species_code,
          esd.export_grade_code
          ORDER BY
            esd.stumpage_rate_effective_date DESC
        ) row_num
      FROM
        ewb_chain esd
      WHERE
        1 = 1
    ) a
  WHERE
    nvl(row_num, 1) = 1
),
filc6 AS (
  SELECT
    a.export_scale_detail_id,
    a.pctg,
    a.subtotal_value,
    a.stumpage_rate_effective_date
  FROM
    (
      SELECT
        esd.export_scale_detail_id,
        esd.timber_mark,
        esd.export_species_code,
        esd.export_grade_code,
        esd.subtotal_value,
        (
          -- FIL %
          CASE WHEN esd.export_grade_code = 'Z' THEN 'N/A' WHEN REGEXP_LIKE(
            esd.export_species_code, '^(FI|CE|CY)$'
          ) THEN '15' WHEN REGEXP_LIKE(
            esd.export_species_code, '^(HE|BA|SP|WH|LO|YE|UU|WB)$'
          ) THEN CASE WHEN esd.subtotal_value BETWEEN 0
          AND 52.23 THEN '10' WHEN esd.subtotal_value BETWEEN 52.24
          AND 53.23 THEN '11' WHEN esd.subtotal_value BETWEEN 53.24
          AND 54.23 THEN '12' WHEN esd.subtotal_value BETWEEN 54.24
          AND 55.23 THEN '13' WHEN esd.subtotal_value BETWEEN 55.24
          AND 56.23 THEN '14' WHEN esd.subtotal_value BETWEEN 56.24
          AND 57.23 THEN '15' WHEN esd.subtotal_value BETWEEN 57.24
          AND 58.23 THEN '16' WHEN esd.subtotal_value BETWEEN 58.24
          AND 59.23 THEN '17' WHEN esd.subtotal_value BETWEEN 59.24
          AND 60.23 THEN '18' WHEN esd.subtotal_value BETWEEN 60.24
          AND 61.23 THEN '19' WHEN esd.subtotal_value BETWEEN 61.24
          AND 62.23 THEN '20' WHEN esd.subtotal_value BETWEEN 62.24
          AND 63.23 THEN '21' WHEN esd.subtotal_value BETWEEN 63.24
          AND 64.23 THEN '22' WHEN esd.subtotal_value BETWEEN 64.24
          AND 65.23 THEN '23' WHEN esd.subtotal_value BETWEEN 65.24
          AND 66.23 THEN '24' WHEN esd.subtotal_value BETWEEN 66.24
          AND 67.23 THEN '25' WHEN esd.subtotal_value BETWEEN 67.24
          AND 68.23 THEN '26' WHEN esd.subtotal_value BETWEEN 68.24
          AND 69.23 THEN '27' WHEN esd.subtotal_value BETWEEN 69.24
          AND 70.23 THEN '28' WHEN esd.subtotal_value BETWEEN 70.24
          AND 71.23 THEN '29' WHEN esd.subtotal_value BETWEEN 71.24
          AND 72.23 THEN '30' WHEN esd.subtotal_value BETWEEN 72.24
          AND 73.23 THEN '31' WHEN esd.subtotal_value BETWEEN 73.24
          AND 74.23 THEN '32' WHEN esd.subtotal_value BETWEEN 74.24
          AND 75.23 THEN '33' WHEN esd.subtotal_value BETWEEN 75.24
          AND 76.23 THEN '34' WHEN esd.subtotal_value BETWEEN 76.24
          AND 1000 THEN '35' ELSE 'ERR' END WHEN REGEXP_LIKE(
            esd.export_species_code, '^(AL|AR|AS|BI|CO|MA)$'
          ) THEN 'N/A' ELSE 'ERR' END
        ) AS pctg,
        esd.stumpage_rate_effective_date,
        ROW_NUMBER() OVER(
          PARTITION BY esd.export_scale_detail_id,
          esd.timber_mark,
          esd.export_species_code,
          esd.export_grade_code
          ORDER BY
            esd.stumpage_rate_effective_date DESC
        ) row_num
      FROM
        ewb_chain esd
      WHERE
        1 = 1
        and esd.stumpage_rate_effective_date >= TO_DATE('2020-12-15', 'YYYY-MM-DD')
    ) a
  WHERE
    nvl(row_num, 1) = 1
),
filc7 AS (
  SELECT
    a.export_scale_detail_id,
    a.pctg,
    a.subtotal_value,
    a.stumpage_rate_effective_date
  FROM
    (
      SELECT
        esd.export_scale_detail_id,
        esd.timber_mark,
        esd.export_species_code,
        esd.export_grade_code,
        esd.subtotal_value,
        (
          -- FIL %
          CASE WHEN esd.export_grade_code = 'Z' THEN 'N/A' WHEN REGEXP_LIKE(
            esd.export_species_code, '^(FI|CE|CY)$'
          ) THEN '15' WHEN REGEXP_LIKE(
            esd.export_species_code, '^(HE|BA|SP|WH|LO|YE|UU|WB)$'
          ) THEN CASE WHEN esd.subtotal_value BETWEEN 0
          AND 40.49 THEN '10' WHEN esd.subtotal_value BETWEEN 40.50
          AND 41.49 THEN '11' WHEN esd.subtotal_value BETWEEN 41.50
          AND 42.49 THEN '12' WHEN esd.subtotal_value BETWEEN 42.50
          AND 43.49 THEN '13' WHEN esd.subtotal_value BETWEEN 43.50
          AND 44.49 THEN '14' WHEN esd.subtotal_value BETWEEN 44.50
          AND 45.49 THEN '15' WHEN esd.subtotal_value BETWEEN 45.50
          AND 46.49 THEN '16' WHEN esd.subtotal_value BETWEEN 46.50
          AND 47.49 THEN '17' WHEN esd.subtotal_value BETWEEN 47.50
          AND 48.49 THEN '18' WHEN esd.subtotal_value BETWEEN 48.50
          AND 49.49 THEN '19' WHEN esd.subtotal_value BETWEEN 49.50
          AND 50.49 THEN '20' WHEN esd.subtotal_value BETWEEN 50.50
          AND 51.49 THEN '21' WHEN esd.subtotal_value BETWEEN 51.50
          AND 52.49 THEN '22' WHEN esd.subtotal_value BETWEEN 52.50
          AND 53.49 THEN '23' WHEN esd.subtotal_value BETWEEN 53.50
          AND 54.49 THEN '24' WHEN esd.subtotal_value BETWEEN 54.50
          AND 55.49 THEN '25' WHEN esd.subtotal_value BETWEEN 55.50
          AND 56.49 THEN '26' WHEN esd.subtotal_value BETWEEN 56.50
          AND 57.49 THEN '27' WHEN esd.subtotal_value BETWEEN 57.50
          AND 58.49 THEN '28' WHEN esd.subtotal_value BETWEEN 58.50
          AND 59.49 THEN '29' WHEN esd.subtotal_value BETWEEN 59.50
          AND 60.49 THEN '30' WHEN esd.subtotal_value BETWEEN 60.50
          AND 61.49 THEN '31' WHEN esd.subtotal_value BETWEEN 61.50
          AND 62.49 THEN '32' WHEN esd.subtotal_value BETWEEN 62.50
          AND 63.49 THEN '33' WHEN esd.subtotal_value BETWEEN 63.50
          AND 64.49 THEN '34' WHEN esd.subtotal_value BETWEEN 64.50
          AND 1000 THEN '35' ELSE 'ERR' END WHEN REGEXP_LIKE(
            esd.export_species_code, '^(AL|AR|AS|BI|CO|MA)$'
          ) THEN 'N/A' ELSE 'ERR' END
        ) AS pctg,
        esd.stumpage_rate_effective_date,
        ROW_NUMBER() OVER(
          PARTITION BY esd.export_scale_detail_id,
          esd.timber_mark,
          esd.export_species_code,
          esd.export_grade_code
          ORDER BY
            esd.stumpage_rate_effective_date
        ) row_num
      FROM
        ewb_chain esd
      WHERE
        1 = 1
        and esd.stumpage_rate_effective_date >= TO_DATE('2020-12-15', 'YYYY-MM-DD')
    ) a
  WHERE
    nvl(row_num, 1) = 1
),
filc8 AS (
  SELECT
    a.export_scale_detail_id,
    a.pctg,
    a.subtotal_value,
    a.stumpage_rate_effective_date
  FROM
    (
      SELECT
        esd.export_scale_detail_id,
        esd.timber_mark,
        esd.export_species_code,
        esd.export_grade_code,
        esd.subtotal_value,
        (
          -- FIL %
          CASE WHEN esd.export_grade_code = 'Z' THEN 'N/A' WHEN REGEXP_LIKE(
            esd.export_species_code, '^(FI|CE|CY)$'
          ) THEN '15' WHEN REGEXP_LIKE(
            esd.export_species_code, '^(HE|BA|SP|WH|LO|YE|UU|WB)$'
          ) THEN CASE WHEN esd.subtotal_value BETWEEN 0
          AND 52.23 THEN '10' WHEN esd.subtotal_value BETWEEN 52.24
          AND 53.23 THEN '11' WHEN esd.subtotal_value BETWEEN 53.24
          AND 54.23 THEN '12' WHEN esd.subtotal_value BETWEEN 54.24
          AND 55.23 THEN '13' WHEN esd.subtotal_value BETWEEN 55.24
          AND 56.23 THEN '14' WHEN esd.subtotal_value BETWEEN 56.24
          AND 57.23 THEN '15' WHEN esd.subtotal_value BETWEEN 57.24
          AND 58.23 THEN '16' WHEN esd.subtotal_value BETWEEN 58.24
          AND 59.23 THEN '17' WHEN esd.subtotal_value BETWEEN 59.24
          AND 60.23 THEN '18' WHEN esd.subtotal_value BETWEEN 60.24
          AND 61.23 THEN '19' WHEN esd.subtotal_value BETWEEN 61.24
          AND 62.23 THEN '20' WHEN esd.subtotal_value BETWEEN 62.24
          AND 63.23 THEN '21' WHEN esd.subtotal_value BETWEEN 63.24
          AND 64.23 THEN '22' WHEN esd.subtotal_value BETWEEN 64.24
          AND 65.23 THEN '23' WHEN esd.subtotal_value BETWEEN 65.24
          AND 66.23 THEN '24' WHEN esd.subtotal_value BETWEEN 66.24
          AND 67.23 THEN '25' WHEN esd.subtotal_value BETWEEN 67.24
          AND 68.23 THEN '26' WHEN esd.subtotal_value BETWEEN 68.24
          AND 69.23 THEN '27' WHEN esd.subtotal_value BETWEEN 69.24
          AND 70.23 THEN '28' WHEN esd.subtotal_value BETWEEN 70.24
          AND 71.23 THEN '29' WHEN esd.subtotal_value BETWEEN 71.24
          AND 72.23 THEN '30' WHEN esd.subtotal_value BETWEEN 72.24
          AND 73.23 THEN '31' WHEN esd.subtotal_value BETWEEN 73.24
          AND 74.23 THEN '32' WHEN esd.subtotal_value BETWEEN 74.24
          AND 75.23 THEN '33' WHEN esd.subtotal_value BETWEEN 75.24
          AND 76.23 THEN '34' WHEN esd.subtotal_value BETWEEN 76.24
          AND 1000 THEN '35' ELSE 'ERR' END WHEN REGEXP_LIKE(
            esd.export_species_code, '^(AL|AR|AS|BI|CO|MA)$'
          ) THEN 'N/A' ELSE 'ERR' END
        ) AS pctg,
        esd.stumpage_rate_effective_date,
        ROW_NUMBER() OVER(
          PARTITION BY esd.export_scale_detail_id,
          esd.timber_mark,
          esd.export_species_code,
          esd.export_grade_code
          ORDER BY
            esd.stumpage_rate_effective_date
        ) row_num
      FROM
        ewb_chain esd
      WHERE
        1 = 1
    ) a
  WHERE
    nvl(row_num, 1) = 1
),
filc9 AS (
  SELECT
    a.export_scale_detail_id,
    a.pctg,
    a.subtotal_value,
    a.stumpage_rate_effective_date
  FROM
    (
      SELECT
        esd.export_scale_detail_id,
        esd.timber_mark,
        esd.export_species_code,
        esd.export_grade_code,
        esd.subtotal_value,
        (
          -- FIL %
          CASE WHEN esd.export_grade_code = 'Z' THEN 'N/A' WHEN REGEXP_LIKE(
            esd.export_species_code, '^(FI|CE|CY)$'
          ) THEN '15' WHEN REGEXP_LIKE(
            esd.export_species_code, '^(HE|BA|SP|WH|LO|YE|UU|WB)$'
          ) THEN CASE WHEN esd.subtotal_value BETWEEN 0
          AND 40.49 THEN '10' WHEN esd.subtotal_value BETWEEN 40.50
          AND 41.49 THEN '11' WHEN esd.subtotal_value BETWEEN 41.50
          AND 42.49 THEN '12' WHEN esd.subtotal_value BETWEEN 42.50
          AND 43.49 THEN '13' WHEN esd.subtotal_value BETWEEN 43.50
          AND 44.49 THEN '14' WHEN esd.subtotal_value BETWEEN 44.50
          AND 45.49 THEN '15' WHEN esd.subtotal_value BETWEEN 45.50
          AND 46.49 THEN '16' WHEN esd.subtotal_value BETWEEN 46.50
          AND 47.49 THEN '17' WHEN esd.subtotal_value BETWEEN 47.50
          AND 48.49 THEN '18' WHEN esd.subtotal_value BETWEEN 48.50
          AND 49.49 THEN '19' WHEN esd.subtotal_value BETWEEN 49.50
          AND 50.49 THEN '20' WHEN esd.subtotal_value BETWEEN 50.50
          AND 51.49 THEN '21' WHEN esd.subtotal_value BETWEEN 51.50
          AND 52.49 THEN '22' WHEN esd.subtotal_value BETWEEN 52.50
          AND 53.49 THEN '23' WHEN esd.subtotal_value BETWEEN 53.50
          AND 54.49 THEN '24' WHEN esd.subtotal_value BETWEEN 54.50
          AND 55.49 THEN '25' WHEN esd.subtotal_value BETWEEN 55.50
          AND 56.49 THEN '26' WHEN esd.subtotal_value BETWEEN 56.50
          AND 57.49 THEN '27' WHEN esd.subtotal_value BETWEEN 57.50
          AND 58.49 THEN '28' WHEN esd.subtotal_value BETWEEN 58.50
          AND 59.49 THEN '29' WHEN esd.subtotal_value BETWEEN 59.50
          AND 60.49 THEN '30' WHEN esd.subtotal_value BETWEEN 60.50
          AND 61.49 THEN '31' WHEN esd.subtotal_value BETWEEN 61.50
          AND 62.49 THEN '32' WHEN esd.subtotal_value BETWEEN 62.50
          AND 63.49 THEN '33' WHEN esd.subtotal_value BETWEEN 63.50
          AND 64.49 THEN '34' WHEN esd.subtotal_value BETWEEN 64.50
          AND 1000 THEN '35' ELSE 'ERR' END WHEN REGEXP_LIKE(
            esd.export_species_code, '^(AL|AR|AS|BI|CO|MA)$'
          ) THEN 'N/A' ELSE 'ERR' END
        ) AS pctg,
        esd.stumpage_rate_effective_date,
        ROW_NUMBER() OVER(
          PARTITION BY esd.export_scale_detail_id,
          esd.timber_mark,
          esd.export_species_code,
          esd.export_grade_code
          ORDER BY
            esd.stumpage_rate_effective_date
        ) row_num
      FROM
        ewb_chain esd
      WHERE
        1 = 1
        and esd.appraisal_category_code = 'P'
    ) a
  WHERE
    nvl(row_num, 1) = 1
),
filc10 AS (
  SELECT
    a.export_scale_detail_id,
    a.pctg,
    a.subtotal_value,
    a.stumpage_rate_effective_date
  FROM
    (
      SELECT
        esd.export_scale_detail_id,
        esd.timber_mark,
        esd.export_species_code,
        esd.export_grade_code,
        esd.subtotal_value,
        (
          -- FIL %
          CASE WHEN esd.export_grade_code = 'Z' THEN 'N/A' WHEN REGEXP_LIKE(
            esd.export_species_code, '^(FI|CE|CY)$'
          ) THEN '15' WHEN REGEXP_LIKE(
            esd.export_species_code, '^(HE|BA|SP|WH|LO|YE|UU|WB)$'
          ) THEN CASE WHEN esd.subtotal_value BETWEEN 0
          AND 52.23 THEN '10' WHEN esd.subtotal_value BETWEEN 52.24
          AND 53.23 THEN '11' WHEN esd.subtotal_value BETWEEN 53.24
          AND 54.23 THEN '12' WHEN esd.subtotal_value BETWEEN 54.24
          AND 55.23 THEN '13' WHEN esd.subtotal_value BETWEEN 55.24
          AND 56.23 THEN '14' WHEN esd.subtotal_value BETWEEN 56.24
          AND 57.23 THEN '15' WHEN esd.subtotal_value BETWEEN 57.24
          AND 58.23 THEN '16' WHEN esd.subtotal_value BETWEEN 58.24
          AND 59.23 THEN '17' WHEN esd.subtotal_value BETWEEN 59.24
          AND 60.23 THEN '18' WHEN esd.subtotal_value BETWEEN 60.24
          AND 61.23 THEN '19' WHEN esd.subtotal_value BETWEEN 61.24
          AND 62.23 THEN '20' WHEN esd.subtotal_value BETWEEN 62.24
          AND 63.23 THEN '21' WHEN esd.subtotal_value BETWEEN 63.24
          AND 64.23 THEN '22' WHEN esd.subtotal_value BETWEEN 64.24
          AND 65.23 THEN '23' WHEN esd.subtotal_value BETWEEN 65.24
          AND 66.23 THEN '24' WHEN esd.subtotal_value BETWEEN 66.24
          AND 67.23 THEN '25' WHEN esd.subtotal_value BETWEEN 67.24
          AND 68.23 THEN '26' WHEN esd.subtotal_value BETWEEN 68.24
          AND 69.23 THEN '27' WHEN esd.subtotal_value BETWEEN 69.24
          AND 70.23 THEN '28' WHEN esd.subtotal_value BETWEEN 70.24
          AND 71.23 THEN '29' WHEN esd.subtotal_value BETWEEN 71.24
          AND 72.23 THEN '30' WHEN esd.subtotal_value BETWEEN 72.24
          AND 73.23 THEN '31' WHEN esd.subtotal_value BETWEEN 73.24
          AND 74.23 THEN '32' WHEN esd.subtotal_value BETWEEN 74.24
          AND 75.23 THEN '33' WHEN esd.subtotal_value BETWEEN 75.24
          AND 76.23 THEN '34' WHEN esd.subtotal_value BETWEEN 76.24
          AND 1000 THEN '35' ELSE 'ERR' END WHEN REGEXP_LIKE(
            esd.export_species_code, '^(AL|AR|AS|BI|CO|MA)$'
          ) THEN 'N/A' ELSE 'ERR' END
        ) AS pctg,
        esd.stumpage_rate_effective_date,
        ROW_NUMBER() OVER(
          PARTITION BY esd.export_scale_detail_id,
          esd.timber_mark,
          esd.export_species_code,
          esd.export_grade_code
          ORDER BY
            esd.stumpage_rate_effective_date
        ) row_num
      FROM
        ewb_chain esd
      WHERE
        1 = 1
        and esd.appraisal_category_code = 'P'
    ) a
  WHERE
    nvl(row_num, 1) = 1
),
filc11 AS (
  SELECT
    esd.export_scale_detail_id,
    (
      -- FIL %
      CASE WHEN esd.export_grade_code = 'Z' THEN 'N/A' WHEN REGEXP_LIKE(
        esd.export_species_code, '^(FI|CE|CY)$'
      ) THEN '15' WHEN REGEXP_LIKE(
        esd.export_species_code, '^(HE|BA|SP|WH|LO|YE|UU|WB)$'
      ) THEN TO_CHAR((SELECT fee_in_lieu_percent FROM (SELECT filp.fee_in_lieu_percent FROM THE.FEE_IN_LIEU_PERCENT filp WHERE NVL((SELECT fepd.export_permit_issue_date FROM THE.EXPORT_PERMIT_DETAIL fepd WHERE fepd.export_permit_detail_number = ?), SYSDATE) > filp.effective_date ORDER BY filp.effective_date DESC) WHERE ROWNUM = 1)) WHEN REGEXP_LIKE(
        esd.export_species_code, '^(AL|AR|AS|BI|CO|MA)$'
      ) THEN 'N/A' ELSE 'ERR' END
    ) AS pctg
  FROM
    THE.export_scale_detail esd
    LEFT OUTER JOIN THE.ads_submitted_timber_mark astm ON astm.timber_mark = esd.timber_mark
    LEFT OUTER JOIN THE.appraisal_data_submission ads ON ads.ecas_id = astm.ecas_id
    LEFT OUTER JOIN THE.appraisal_data_submission_ctrl adsc ON adsc.ecas_id = ads.ecas_id
    LEFT OUTER JOIN THE.appraised_worksheet aw ON aw.ecas_id = adsc.ecas_id
    LEFT OUTER JOIN THE.appraised_stumpage_rate asr ON asr.appraised_worksheet_id = aw.appraised_worksheet_id
    LEFT OUTER JOIN THE.stumpage_rate_subtotal srs ON srs.appraised_stumpage_rate_id = asr.appraised_stumpage_rate_id
  WHERE
    esd.EXPORT_PERMIT_DETAIL_NUMBER = ?
),
filc12 AS (
  SELECT
    a.export_scale_detail_id,
    a.pctg,
    a.subtotal_value,
    a.stumpage_rate_effective_date
  FROM
    (
      SELECT
        esd.export_scale_detail_id,
        esd.timber_mark,
        esd.export_species_code,
        esd.export_grade_code,
        esd.subtotal_value,
        (
          -- FIL %
          CASE WHEN esd.export_grade_code = 'Z' THEN 'N/A' WHEN REGEXP_LIKE(
            esd.export_species_code, '^(FI|CE|CY)$'
          ) THEN '15' WHEN REGEXP_LIKE(
            esd.export_species_code, '^(HE|BA|SP|WH|LO|YE|UU|WB)$'
          ) THEN CASE WHEN esd.subtotal_value BETWEEN 0
          AND 52.23 THEN '10' WHEN esd.subtotal_value BETWEEN 52.24
          AND 53.23 THEN '11' WHEN esd.subtotal_value BETWEEN 53.24
          AND 54.23 THEN '12' WHEN esd.subtotal_value BETWEEN 54.24
          AND 55.23 THEN '13' WHEN esd.subtotal_value BETWEEN 55.24
          AND 56.23 THEN '14' WHEN esd.subtotal_value BETWEEN 56.24
          AND 57.23 THEN '15' WHEN esd.subtotal_value BETWEEN 57.24
          AND 58.23 THEN '16' WHEN esd.subtotal_value BETWEEN 58.24
          AND 59.23 THEN '17' WHEN esd.subtotal_value BETWEEN 59.24
          AND 60.23 THEN '18' WHEN esd.subtotal_value BETWEEN 60.24
          AND 61.23 THEN '19' WHEN esd.subtotal_value BETWEEN 61.24
          AND 62.23 THEN '20' WHEN esd.subtotal_value BETWEEN 62.24
          AND 63.23 THEN '21' WHEN esd.subtotal_value BETWEEN 63.24
          AND 64.23 THEN '22' WHEN esd.subtotal_value BETWEEN 64.24
          AND 65.23 THEN '23' WHEN esd.subtotal_value BETWEEN 65.24
          AND 66.23 THEN '24' WHEN esd.subtotal_value BETWEEN 66.24
          AND 67.23 THEN '25' WHEN esd.subtotal_value BETWEEN 67.24
          AND 68.23 THEN '26' WHEN esd.subtotal_value BETWEEN 68.24
          AND 69.23 THEN '27' WHEN esd.subtotal_value BETWEEN 69.24
          AND 70.23 THEN '28' WHEN esd.subtotal_value BETWEEN 70.24
          AND 71.23 THEN '29' WHEN esd.subtotal_value BETWEEN 71.24
          AND 72.23 THEN '30' WHEN esd.subtotal_value BETWEEN 72.24
          AND 73.23 THEN '31' WHEN esd.subtotal_value BETWEEN 73.24
          AND 74.23 THEN '32' WHEN esd.subtotal_value BETWEEN 74.24
          AND 75.23 THEN '33' WHEN esd.subtotal_value BETWEEN 75.24
          AND 76.23 THEN '34' WHEN esd.subtotal_value BETWEEN 76.24
          AND 1000 THEN '35' ELSE 'ERR' END WHEN REGEXP_LIKE(
            esd.export_species_code, '^(AL|AR|AS|BI|CO|MA)$'
          ) THEN 'N/A' ELSE 'ERR' END
        ) AS pctg,
        esd.stumpage_rate_effective_date,
        ROW_NUMBER() OVER(
          PARTITION BY esd.export_scale_detail_id,
          esd.timber_mark,
          esd.export_species_code,
          esd.export_grade_code
          ORDER BY
            esd.stumpage_rate_effective_date
        ) row_num
      FROM
        ewb_chain esd
      WHERE
        1 = 1
        and esd.stumpage_rate_effective_date = TO_DATE('2020-12-15', 'YYYY-MM-DD')
    ) a
  WHERE
    nvl(row_num, 1) = 1
),
-- S1
cur AS (
select
  PERMIT,
  export_scale_detail_id,
  application_number,
  org_unit_no,
  PERMIT_APPLICATION_DATE,
  AMV_DATE,
  query_section,
  timber_mark_issue_date,
  tender_opening_dt,
  worksheet_reference_type_code,
  BLANKET_ROAD_MARK,
  FILE_TYPE,
  TIMBER_MARK,
  SPECIES,
  GRADE,
  to_number(VOLUME) volume,
  AMV,
  fil,
  ewb,
  FRZ,
  "PACKAGE",
  stumpage_rate_effective_date,
  APPRAISAL_CATEGORY_CODE,
  APPRAISAL_STATUS,
  APPRAISAL_METHOD,
  CASE
    WHEN MULTIPLICATION_FACTOR = 'ERR' THEN
      'ERR'
    ELSE
      TO_CHAR((MULTIPLICATION_FACTOR - 1) * 100)
  END
  MULTIPLICATION_FACTOR
FROM
  (
    select
      PERMIT_APPLICATION_DATE,
      export_scale_detail_id,
      application_number,
      org_unit_no,
      "PACKAGE",
      TIMBER_MARK,
      SPECIES,
      GRADE,
      to_number(VOLUME) volume,
      PERMIT,
      AMV_DATE,
      AMV,
      FILE_TYPE,
      APPRAISAL_STATUS,
      APPRAISAL_METHOD,
      min(stumpage_rate_effective_Date) stumpage_rate_effective_date,
      fil,
      ewb,
      MULTIPLICATION_FACTOR,
      timber_mark_issue_date,
      tender_opening_dt,
      worksheet_reference_type_code,
      BLANKET_ROAD_MARK,
      APPRAISAL_CATEGORY_CODE,
      FRZ,
      query_section,
      ROW_NUMBER() OVER(
        PARTITION BY PERMIT, TIMBER_MARK,
        SPECIES,
        GRADE,
        "PACKAGE"
        ORDER BY
          query_section
      ) row_num
    from
      (
        (
          SELECT
            DISTINCT NVL(
              TO_CHAR(APPLICATION_DATE, 'YYYY-MM-DD'),
              'ERR'
            ) PERMIT_APPLICATION_DATE,
            a.export_scale_detail_id,
            a.application_number,
            a.org_unit_no,
            NVL(
              TO_CHAR(PACKAGE_NUMBER),
              'ERR'
            ) "PACKAGE",
            NVL(TIMBER_MARK, 'ERR') TIMBER_MARK,
            NVL(EXPORT_SPECIES_CODE, 'ERR') SPECIES,
            NVL(EXPORT_GRADE_CODE, 'ERR') GRADE,
            NVL(
              TO_CHAR(
                SUM(SPECIES_GRADE_VOLUME)
              ),
              'ERR'
            ) VOLUME,
            NVL(
              TO_CHAR(EXPORT_PERMIT_DETAIL_NUMBER),
              'ERR'
            ) PERMIT,
            (
              CASE WHEN EXPORT_SPECIES_CODE in ('AL', 'AR', 'AS', 'BI', 'CO', 'MA') THEN '' ELSE NVL(
                TO_CHAR(EFFECTIVE_DATE, 'YYYY-MM-DD'),
                'ERR'
              ) END
            ) AMV_DATE,
            (
              CASE WHEN EXPORT_SPECIES_CODE in ('AL', 'AR', 'AS', 'BI', 'CO', 'MA') THEN '1' ELSE NVL(
                TO_CHAR(
                  AVERAGE_MARKET_PRICE, '999999.99'
                ),
                'ERR'
              ) END
            ) AMV,
            NVL(FILE_TYPE_CODE, 'ERR') FILE_TYPE,
            NVL(APPRAISAL_STATUS_CODE, 'ERR') APPRAISAL_STATUS,
            NVL(APPRAISAL_METHOD_CODE, 'ERR') APPRAISAL_METHOD,
            NVL(
              TO_CHAR(
                a.STUMPAGE_RATE_EFFECTIVE_DATE,
                'YYYY-MM-DD'
              ),
              'ERR'
            ) STUMPAGE_RATE_EFFECTIVE_DATE,
            CASE WHEN TIMBER_MARK = 'A95353' THEN '14' WHEN TIMBER_MARK = 'TA0275' THEN '10' WHEN TENDER_OPENING_DT >= TO_DATE('2019-08-29', 'YYYY-MM-DD')
            AND TENDER_OPENING_DT < TO_DATE('2020-01-09', 'YYYY-MM-DD') THEN NVL(f.pctg, 'ERR') WHEN TENDER_OPENING_DT >= TO_DATE('2020-01-09', 'YYYY-MM-DD')
            AND TENDER_OPENING_DT < TO_DATE('2021-01-07', 'YYYY-MM-DD') THEN NVL(f2.pctg, 'ERR') WHEN TENDER_OPENING_DT >= TO_DATE('2021-01-07', 'YYYY-MM-DD') THEN NVL(f3.pctg, 'ERR') ELSE 'ERR' END FIL,
            CASE WHEN TENDER_OPENING_DT >= TO_DATE('2019-08-29', 'YYYY-MM-DD')
            AND TENDER_OPENING_DT < TO_DATE('2020-01-09', 'YYYY-MM-DD') THEN NVL(
              TO_CHAR(f.subtotal_value, '99999.99'),
              ''
            ) WHEN TENDER_OPENING_DT >= TO_DATE('2020-01-09', 'YYYY-MM-DD')
            AND TENDER_OPENING_DT < TO_DATE('2021-01-07', 'YYYY-MM-DD') THEN NVL(
              TO_CHAR(f2.subtotal_value, '99999.99'),
              ''
            ) WHEN TENDER_OPENING_DT >= TO_DATE('2021-01-07', 'YYYY-MM-DD') THEN NVL(
              TO_CHAR(f3.subtotal_value, '99999.99'),
              ''
            ) ELSE '' END EWB,
            NVL(
              TO_CHAR(
                THE.LEXIS_POLICY.GET_POLICY_PCT_INCREASE(
                  a.application_date, a.org_unit_no
                )/ 100 + 1
              ),
              'ERR'
            ) MULTIPLICATION_FACTOR,
            NVL(
              TO_CHAR(ISSUE_DATE, 'YYYY-MM-DD'),
              'ERR'
            ) TIMBER_MARK_ISSUE_DATE,
            NVL(
              TO_CHAR(TENDER_OPENING_DT),
              'ERR'
            ) TENDER_OPENING_DT,
            NVL(
              a.worksheet_reference_type_code,
              ''
            ) worksheet_reference_type_code,
            '' BLANKET_ROAD_MARK,
            APPRAISAL_CATEGORY_CODE,
            NVL(
              TO_CHAR(
                SUM(a.frz)
              ),
              ''
            ) FRZ,
            'Section 1: Fully Appraised BCTS TMs effective July 1 2019' QUERY_SECTION
          FROM
            all_tables a
            LEFT OUTER JOIN filc1 f ON a.export_scale_detail_id = f.export_scale_detail_id
            LEFT OUTER JOIN filc2 f2 ON a.export_scale_detail_id = f2.export_scale_detail_id
            LEFT OUTER JOIN filc3 f3 ON a.export_scale_detail_id = f3.export_scale_detail_id -- Section1_2
          WHERE
            a.stumpage_rte_subtotal_typ_code = 'EWB' -- Section1_3: file_type_code BETWEEN A20-27 OR B20-B23
            AND (
              REGEXP_LIKE(
                FILE_TYPE_CODE, '^A2(0|1|2|3|4|5|6|7)$'
              )
              OR REGEXP_LIKE(FILE_TYPE_CODE, '^B2(0|1|2|3)$')
            ) -- Seciton1_4: HARVEST_SALE.TENDER_OPENING_DT is on or after July 8 2019
            AND TENDER_OPENING_DT >= TO_DATE('2019-08-29', 'YYYY-MM-DD') -- Section1_1
            AND a.export_permit_detail_number = ?
            AND a.STUMPAGE_RATE_EFFECTIVE_DATE = (
              CASE WHEN TENDER_OPENING_DT >= TO_DATE('2019-08-29', 'YYYY-MM-DD')
              AND TENDER_OPENING_DT < TO_DATE('2020-01-09', 'YYYY-MM-DD') THEN f.STUMPAGE_RATE_EFFECTIVE_DATE WHEN TENDER_OPENING_DT >= TO_DATE('2021-01-09', 'YYYY-MM-DD')
              AND TENDER_OPENING_DT < TO_DATE('2021-01-07', 'YYYY-MM-DD') THEN f2.STUMPAGE_RATE_EFFECTIVE_DATE ELSE f3.STUMPAGE_RATE_EFFECTIVE_DATE END
            )
          GROUP BY
            APPLICATION_DATE,
            a.export_scale_detail_id,
            a.application_number,
            a.org_unit_no,
            PACKAGE_NUMBER,
            TIMBER_MARK,
            EXPORT_SPECIES_CODE,
            EXPORT_GRADE_CODE,
            EXPORT_PERMIT_DETAIL_NUMBER,
            EFFECTIVE_DATE,
            AVERAGE_MARKET_PRICE,
            FILE_TYPE_CODE,
            APPRAISAL_STATUS_CODE,
            APPRAISAL_METHOD_CODE,
            a.STUMPAGE_RATE_EFFECTIVE_DATE,
            f.pctg,
            f2.pctg,
            f3.pctg,
            a.application_date,
            a.org_unit_no,
            f.subtotal_value,
            f2.subtotal_value,
            f3.subtotal_value,
            ISSUE_DATE,
            TENDER_OPENING_DT,
            a.worksheet_reference_type_code,
            APPRAISAL_CATEGORY_CODE
          UNION ALL
            --
            -- S2
            --
          SELECT
            DISTINCT NVL(
              TO_CHAR(APPLICATION_DATE, 'YYYY-MM-DD'),
              'ERR'
            ) PERMIT_APPLICATION_DATE,
            a.export_scale_detail_id,
            a.application_number,
            a.org_unit_no,
            NVL(
              TO_CHAR(PACKAGE_NUMBER),
              'ERR'
            ) "PACKAGE",
            NVL(TIMBER_MARK, 'ERR') TIMBER_MARK,
            NVL(EXPORT_SPECIES_CODE, 'ERR') SPECIES,
            NVL(EXPORT_GRADE_CODE, 'ERR') GRADE,
            NVL(
              TO_CHAR(
                SUM(SPECIES_GRADE_VOLUME)
              ),
              'ERR'
            ) VOLUME,
            NVL(
              TO_CHAR(EXPORT_PERMIT_DETAIL_NUMBER),
              'ERR'
            ) PERMIT,
            (
              CASE WHEN EXPORT_SPECIES_CODE in ('AL', 'AR', 'AS', 'BI', 'CO', 'MA') THEN '' ELSE NVL(
                TO_CHAR(EFFECTIVE_DATE, 'YYYY-MM-DD'),
                'ERR'
              ) END
            ) AMV_DATE,
            (
              CASE WHEN EXPORT_SPECIES_CODE in ('AL', 'AR', 'AS', 'BI', 'CO', 'MA') THEN '1' ELSE NVL(
                TO_CHAR(
                  AVERAGE_MARKET_PRICE, '999999.99'
                ),
                'ERR'
              ) END
            ) AMV,
            NVL(FILE_TYPE_CODE, 'ERR') FILE_TYPE,
            NVL(APPRAISAL_STATUS_CODE, 'ERR') APPRAISAL_STATUS,
            NVL(APPRAISAL_METHOD_CODE, 'ERR') APPRAISAL_METHOD,
            NVL(
              TO_CHAR(
                a.STUMPAGE_RATE_EFFECTIVE_DATE,
                'YYYY-MM-DD'
              ),
              'ERR'
            ) STUMPAGE_RATE_EFFECTIVE_DATE,
            (
              CASE WHEN a.APPLICATION_DATE >= TO_DATE('2021-04-01', 'YYYY-MM-DD') THEN --table 2
              (
                CASE WHEN NVL(EXTEND_DATE, EXPIRY_DATE) <= TO_DATE('2020-12-15', 'YYYY-MM-DD') THEN f3.pctg WHEN a.APPRAISAL_CATEGORY_CODE = 'P' THEN f.pctg WHEN a.STUMPAGE_RATE_EFFECTIVE_DATE >= TO_DATE('2020-12-15', 'YYYY-MM-DD')
                AND a.STUMPAGE_RATE_EFFECTIVE_DATE < TO_DATE('2021-03-31', 'YYYY-MM-DD') THEN f7.pctg ELSE f5.pctg END
              ) ELSE --table 1
              (
                CASE WHEN NVL(EXTEND_DATE, EXPIRY_DATE) <= TO_DATE('2020-12-15', 'YYYY-MM-DD') THEN f4.pctg WHEN a.APPRAISAL_CATEGORY_CODE = 'P' THEN f2.pctg WHEN a.ISSUE_DATE <= TO_DATE('2020-12-15', 'YYYY-MM-DD') THEN f8.pctg ELSE f6.pctg END
              ) END
            ) FIL,
            (
              CASE WHEN a.APPLICATION_DATE >= TO_DATE('2021-04-01', 'YYYY-MM-DD') THEN --table 2
              (
                CASE WHEN NVL(EXTEND_DATE, EXPIRY_DATE) <= TO_DATE('2020-12-15', 'YYYY-MM-DD') THEN NVL(
                  TO_CHAR(f3.subtotal_value, '99999.99'),
                  ''
                ) WHEN a.APPRAISAL_CATEGORY_CODE = 'P' THEN NVL(
                  TO_CHAR(f.subtotal_value, '99999.99'),
                  ''
                ) WHEN a.ISSUE_DATE >= TO_DATE('2020-12-15', 'YYYY-MM-DD') THEN NVL(
                  TO_CHAR(f7.subtotal_value, '99999.99'),
                  ''
                ) ELSE NVL(
                  TO_CHAR(f5.subtotal_value, '99999.99'),
                  ''
                ) END
              ) ELSE --table 1
              (
                CASE WHEN NVL(EXTEND_DATE, EXPIRY_DATE) <= TO_DATE('2020-12-15', 'YYYY-MM-DD') THEN NVL(
                  TO_CHAR(f4.subtotal_value, '99999.99'),
                  ''
                ) WHEN a.APPRAISAL_CATEGORY_CODE = 'P' THEN NVL(
                  TO_CHAR(f2.subtotal_value, '99999.99'),
                  ''
                ) WHEN a.ISSUE_DATE <= TO_DATE('2020-12-15', 'YYYY-MM-DD') THEN NVL(
                  TO_CHAR(f8.subtotal_value, '99999.99'),
                  ''
                ) ELSE NVL(
                  TO_CHAR(f6.subtotal_value, '99999.99'),
                  ''
                ) END
              ) END
            ) EWB,
            NVL(
              TO_CHAR(
                THE.LEXIS_POLICY.GET_POLICY_PCT_INCREASE(
                  a.application_date, a.org_unit_no
                )/ 100 + 1
              ),
              'ERR'
            ) MULTIPLICATION_FACTOR,
            NVL(
              TO_CHAR(ISSUE_DATE, 'YYYY-MM-DD'),
              'ERR'
            ) TIMBER_MARK_ISSUE_DATE,
            NVL(
              TO_CHAR(TENDER_OPENING_DT),
              ''
            ) TENDER_OPENING_DT,
            NVL(
              a.worksheet_reference_type_code,
              ''
            ) worksheet_reference_type_code,
            '' BLANKET_ROAD_MARK,
            APPRAISAL_CATEGORY_CODE,
            NVL(
              TO_CHAR(
                SUM(a.frz)
              ),
              ''
            ) FRZ,
            'Section 2: All other Fully Appraised TMs (i.e. non-BCTS TM) that are issued on or after Dec 15 2019' QUERY_SECTION
          FROM
            all_tables a
            LEFT OUTER JOIN filc9 f ON a.export_scale_detail_id = f.export_scale_detail_id
            LEFT OUTER JOIN filc10 f2 ON a.export_scale_detail_id = f2.export_scale_detail_id
            LEFT OUTER JOIN filc5 f3 ON a.export_scale_detail_id = f3.export_scale_detail_id
            LEFT OUTER JOIN filc6 f4 ON a.export_scale_detail_id = f4.export_scale_detail_id
            LEFT OUTER JOIN filc7 f5 ON a.export_scale_detail_id = f5.export_scale_detail_id
            LEFT OUTER JOIN filc8 f6 ON a.export_scale_detail_id = f6.export_scale_detail_id
            LEFT OUTER JOIN filc4 f7 ON a.export_scale_detail_id = f7.export_scale_detail_id
            LEFT OUTER JOIN filc12 f8 ON a.export_scale_detail_id = f8.export_scale_detail_id -- Section2_1
          WHERE
            a.export_permit_detail_number = ? -- Section2_2
            AND UPPER(
              a.stumpage_rte_subtotal_typ_code
            ) = 'EWB' -- Section2_3
            AND UPPER(FILE_TYPE_CODE) NOT IN ('B08', 'B09', 'B13', 'B14')
            AND NOT REGEXP_LIKE(
              FILE_TYPE_CODE, '^A2(0|1|2|3|4|5|6|7)$'
            )
            AND NOT REGEXP_LIKE(FILE_TYPE_CODE, '^B2(0|1|2|3)$')
            AND a.STUMPAGE_RATE_EFFECTIVE_DATE =(
              CASE WHEN a.APPLICATION_DATE >= TO_DATE('2021-04-01', 'YYYY-MM-DD') THEN --table 2
              (
                CASE WHEN NVL(EXTEND_DATE, EXPIRY_DATE) <= TO_DATE('2020-12-15', 'YYYY-MM-DD') THEN f3.STUMPAGE_RATE_EFFECTIVE_DATE WHEN a.APPRAISAL_CATEGORY_CODE = 'P' THEN f.STUMPAGE_RATE_EFFECTIVE_DATE WHEN a.ISSUE_DATE >= TO_DATE('2020-12-15', 'YYYY-MM-DD') THEN f7.STUMPAGE_RATE_EFFECTIVE_DATE ELSE f5.STUMPAGE_RATE_EFFECTIVE_DATE END
              ) ELSE (
                CASE WHEN NVL(EXTEND_DATE, EXPIRY_DATE) <= TO_DATE('2020-12-15', 'YYYY-MM-DD') THEN f4.STUMPAGE_RATE_EFFECTIVE_DATE WHEN a.APPRAISAL_CATEGORY_CODE = 'P' THEN f2.STUMPAGE_RATE_EFFECTIVE_DATE WHEN a.ISSUE_DATE <= TO_DATE('2020-12-15', 'YYYY-MM-DD') THEN f8.STUMPAGE_RATE_EFFECTIVE_DATE ELSE f6.STUMPAGE_RATE_EFFECTIVE_DATE END
              ) END
            )
          GROUP BY
            APPLICATION_DATE,
            a.export_scale_detail_id,
            a.application_number,
            a.org_unit_no,
            PACKAGE_NUMBER,
            TIMBER_MARK,
            EXPORT_SPECIES_CODE,
            EXPORT_GRADE_CODE,
            EXPORT_PERMIT_DETAIL_NUMBER,
            EFFECTIVE_DATE,
            AVERAGE_MARKET_PRICE,
            FILE_TYPE_CODE,
            APPRAISAL_STATUS_CODE,
            APPRAISAL_METHOD_CODE,
            a.application_date,
            a.org_unit_no,
            f.subtotal_value,
            f2.subtotal_value,
            f3.subtotal_value,
            f4.subtotal_value,
            f5.subtotal_value,
            f6.subtotal_value,
            f7.subtotal_value,
            f8.subtotal_value,
            a.STUMPAGE_RATE_EFFECTIVE_DATE,
            f.pctg,
            f2.pctg,
            f3.pctg,
            f4.pctg,
            f5.pctg,
            f6.pctg,
            f7.pctg,
            f8.pctg,
            STUMPAGE_RTE_SUBTOTAL_TYP_CODE,
            ISSUE_DATE,
            EXPIRY_DATE,
            EXTEND_DATE,
            worksheet_reference_type_code,
            TENDER_OPENING_DT,
            APPRAISAL_CATEGORY_CODE
          UNION ALL
            --
            -- S3
            --
          SELECT
            DISTINCT NVL(
              TO_CHAR(APPLICATION_DATE, 'YYYY-MM-DD'),
              'ERR'
            ) PERMIT_APPLICATION_DATE,
            a.export_scale_detail_id,
            a.application_number,
            a.org_unit_no,
            NVL(
              TO_CHAR(PACKAGE_NUMBER),
              'ERR'
            ) "PACKAGE",
            NVL(TIMBER_MARK, 'ERR') TIMBER_MARK,
            NVL(EXPORT_SPECIES_CODE, 'ERR') SPECIES,
            NVL(EXPORT_GRADE_CODE, 'ERR') GRADE,
            NVL(
              TO_CHAR(
                SUM(SPECIES_GRADE_VOLUME)
              ),
              'ERR'
            ) VOLUME,
            NVL(
              TO_CHAR(EXPORT_PERMIT_DETAIL_NUMBER),
              'ERR'
            ) PERMIT,
            (
              CASE WHEN EXPORT_SPECIES_CODE in ('AL', 'AR', 'AS', 'BI', 'CO', 'MA') THEN '' ELSE NVL(
                TO_CHAR(EFFECTIVE_DATE, 'YYYY-MM-DD'),
                'ERR'
              ) END
            ) AMV_DATE,
            (
              CASE WHEN EXPORT_SPECIES_CODE in ('AL', 'AR', 'AS', 'BI', 'CO', 'MA') THEN '1' ELSE NVL(
                TO_CHAR(
                  AVERAGE_MARKET_PRICE, '999999.99'
                ),
                'ERR'
              ) END
            ) AMV,
            NVL(FILE_TYPE_CODE, 'ERR') FILE_TYPE,
            '' APPRAISAL_STATUS,
            '' APPRAISAL_METHOD_CODE,
            '' STUMPAGE_RATE_EFFECTIVE_DATE,
            NVL(f.pctg, 'ERR') FIL,
            '' EWB,
            NVL(
              TO_CHAR(
                THE.LEXIS_POLICY.GET_POLICY_PCT_INCREASE(
                  a.application_date, a.org_unit_no
                )/ 100 + 1
              ),
              'ERR'
            ) MULTIPLICATION_FACTOR,
            (
              CASE WHEN a.worksheet_reference_type_code = 'RP'
              OR a.FILE_TYPE_CODE = 'B09'
              OR a.rp_timber_mark IS NOT NULL THEN NVL(
                TO_CHAR(ISSUE_DATE, 'YYYY-MM-DD'),
                ''
              ) ELSE NVL(
                TO_CHAR(ISSUE_DATE, 'YYYY-MM-DD'),
                'ERR'
              ) END
            ) TIMBER_MARK_ISSUE_DATE,
            (
              CASE WHEN a.worksheet_reference_type_code IN ('DK', 'DKC')
              AND (
                REGEXP_LIKE(
                  FILE_TYPE_CODE, '^A2(0|1|2|3|4|5|6|7)$'
                )
                OR REGEXP_LIKE(FILE_TYPE_CODE, '^B2(0|1|2|3)$')
              ) THEN NVL(
                TO_CHAR(TENDER_OPENING_DT),
                'ERR'
              ) ELSE NVL(
                TO_CHAR(TENDER_OPENING_DT),
                ''
              ) END
            ) TENDER_OPENING_DT,
            (
              CASE WHEN a.FILE_TYPE_CODE = 'B09'
              OR a.rp_timber_mark IS NOT NULL THEN NVL(
                worksheet_reference_type_code, ''
              ) ELSE NVL(
                worksheet_reference_type_code, 'ERR'
              ) END
            ) worksheet_reference_type_code,
            (
              CASE WHEN a.worksheet_reference_type_code = 'RP' THEN (
                CASE WHEN a.rp_timber_mark IS NOT NULL THEN 'RP' ELSE 'ERR' END
              ) ELSE (
                CASE WHEN a.rp_timber_mark IS NOT NULL THEN 'RP' ELSE '' END
              ) END
            ) BLANKET_ROAD_MARK,
            APPRAISAL_CATEGORY_CODE,
            NVL(
              TO_CHAR(
                SUM(a.frz)
              ),
              ''
            ) FRZ,
            'Section 3: All Non-Appraised TMs (Miscellaneous Timber Pricing Policy - Chapter 7, Coast Appraisal Manual)' QUERY_SECTION
          FROM
            all_tables a
            LEFT OUTER JOIN filc11 f ON a.export_scale_detail_id = f.export_scale_detail_id -- SECTION 3_1
          WHERE
            a.export_permit_detail_number = ?
            AND (
              --SECTION3_2
              (
                a.worksheet_reference_type_code in (
                  'CF', 'CRA', 'DT', 'DR', 'GBR', 'GBN',
                  'GRP', 'LT', 'MD', 'PH', 'SRD', 'SFP',
                  'WL'
                )
              ) --SECTION3_3
              OR (
                a.worksheet_reference_type_code in ('DK', 'DKC', 'DPD', 'DPC')
              ) --SECTION3_4
              OR FILE_TYPE_CODE = 'B09' --SECTION3_5
              OR a.rp_timber_mark IS NOT NULL
              OR a.timber_mark = 'BCOMB6'
            )
            AND a.timber_mark NOT IN (
              'TA0912', 'TA0978', 'TA1110', 'A0912',
              'A0978', 'A1110'
            )
          GROUP BY
            APPLICATION_DATE,
            a.export_scale_detail_id,
            a.application_number,
            a.org_unit_no,
            PACKAGE_NUMBER,
            TIMBER_MARK,
            EXPORT_SPECIES_CODE,
            EXPORT_GRADE_CODE,
            EXPORT_PERMIT_DETAIL_NUMBER,
            EFFECTIVE_DATE,
            AVERAGE_MARKET_PRICE,
            FILE_TYPE_CODE,
            APPRAISAL_STATUS_CODE,
            APPRAISAL_METHOD_CODE,
            STUMPAGE_RATE_EFFECTIVE_DATE,
            f.pctg,
            STUMPAGE_RTE_SUBTOTAL_TYP_CODE,
            a.application_date,
            a.org_unit_no,
            ISSUE_DATE,
            TENDER_OPENING_DT,
            worksheet_reference_type_code,
            a.rp_timber_mark,
            APPRAISAL_CATEGORY_CODE -- Section 4
            )
        union
          (
            select
              permit_application_date,
              export_scale_detail_id,
              application_number,
              org_unit_no,
              package,
              timber_mark,
              species,
              grade,
              volume,
              permit,
              amv_date,
              amv,
              file_type,
              appraisal_status,
              appraisal_method,
              STUMPAGE_RATE_EFFECTIVE_DATE,
              case when grade = 'Z' then 'N/A' when species in ('FI', 'CE', 'CY') then '15' when species in (
                'HE', 'BA', 'SP', 'WH', 'LO', 'YE', 'UU',
                'WB'
              )
              and grade not in ('U', 'X', 'Y', 'Z') then '10' when species in (
                'HE', 'BA', 'SP', 'WH', 'LO', 'YE', 'UU',
                'WB'
              )
              and grade in ('U', 'X', 'Y', 'Z') then '5' when species in ('AL', 'AR', 'AS', 'BI', 'CO', 'MA') THEN 'N/A' else '0' END FIL,
              EWB,
              MULTIPLICATION_FACTOR,
              TIMBER_MARK_ISSUE_DATE,
              TENDER_OPENING_DT,
              worksheet_reference_type_code,
              BLANKET_ROAD_MARK,
              APPRAISAL_CATEGORY_CODE,
              FRZ,
              QUERY_SECTION
            from
              (
                SELECT
                  DISTINCT NVL(
                    TO_CHAR(APPLICATION_DATE, 'YYYY-MM-DD'),
                    'ERR'
                  ) PERMIT_APPLICATION_DATE,
                  a.export_scale_detail_id,
                  a.application_number,
                  a.ORG_UNIT_NO,
                  NVL(
                    TO_CHAR(a.PACKAGE_NUMBER),
                    'ERR'
                  ) "PACKAGE",
                  NVL(a.TIMBER_MARK, 'ERR') TIMBER_MARK,
                  NVL(a.EXPORT_SPECIES_CODE, 'ERR') SPECIES,
                  NVL(a.EXPORT_GRADE_CODE, 'ERR') GRADE,
                  NVL(
                    TO_CHAR(SPECIES_GRADE_VOLUME),
                    'ERR'
                  ) VOLUME,
                  NVL(
                    TO_CHAR(
                      a.EXPORT_PERMIT_DETAIL_NUMBER
                    ),
                    'ERR'
                  ) PERMIT,
                  (
                    CASE WHEN a.EXPORT_SPECIES_CODE in ('AL', 'AR', 'AS', 'BI', 'CO', 'MA') THEN '' ELSE NVL(
                      TO_CHAR(
                        a.EFFECTIVE_DATE, 'YYYY-MM-DD'
                      ),
                      'ERR'
                    ) END
                  ) AMV_DATE,
                  (
                    CASE WHEN a.EXPORT_SPECIES_CODE in ('AL', 'AR', 'AS', 'BI', 'CO', 'MA') THEN '1' ELSE NVL(
                      TO_CHAR(
                        a.AVERAGE_MARKET_PRICE, '999999.99'
                      ),
                      'ERR'
                    ) END
                  ) AMV,
                  NVL(FILE_TYPE_CODE, 'ERR') FILE_TYPE,
                  NVL(APPRAISAL_STATUS_CODE, 'ERR') APPRAISAL_STATUS,
                  NVL(
                    a.APPRAISAL_METHOD_CODE, 'ERR'
                  ) APPRAISAL_METHOD,
                  NVL(
                    TO_CHAR(
                      STUMPAGE_RATE_EFFECTIVE_DATE, 'YYYY-MM-DD'
                    ),
                    'ERR'
                  ) STUMPAGE_RATE_EFFECTIVE_DATE,
                  '' EWB,
                  NVL(
                    TO_CHAR(
                      THE.LEXIS_POLICY.GET_POLICY_PCT_INCREASE(application_date, org_unit_no)/ 100 + 1
                    ),
                    'ERR'
                  ) MULTIPLICATION_FACTOR,
                  NVL(
                    TO_CHAR(ISSUE_DATE, 'YYYY-MM-DD'),
                    'ERR'
                  ) TIMBER_MARK_ISSUE_DATE,
                  NVL(
                    TO_CHAR(TENDER_OPENING_DT),
                    ''
                  ) TENDER_OPENING_DT,
                  NVL(
                    a.worksheet_reference_type_code,
                    ''
                  ) worksheet_reference_type_code,
                  '' BLANKET_ROAD_MARK,
                  APPRAISAL_CATEGORY_CODE,
                  NVL(
                    TO_CHAR(
                      SUM(a.frz)
                    ),
                    ''
                  ) as frz,
                  'Section 4: All other line items' QUERY_SECTION,
                  ROW_NUMBER() OVER(
                    PARTITION BY a.export_permit_detail_number, a.timber_mark,
                    a.export_species_code,
                    a.export_grade_code,
                    a.PACKAGE_NUMBER
                    ORDER BY
                      a.stumpage_rate_effective_date
                  ) row_num
                FROM
                  all_tables a
                WHERE
                  1 = 1
                GROUP BY
                  a.APPLICATION_DATE,
                  a.export_scale_detail_id,
                  a.application_number,
                  a.org_unit_no,
                  a.PACKAGE_NUMBER,
                  a.TIMBER_MARK,
                  a.EXPORT_SPECIES_CODE,
                  a.EXPORT_GRADE_CODE,
                  a.EXPORT_PERMIT_DETAIL_NUMBER,
                  a.EFFECTIVE_DATE,
                  a.AVERAGE_MARKET_PRICE,
                  FILE_TYPE_CODE,
                  APPRAISAL_STATUS_CODE,
                  a.APPRAISAL_METHOD_CODE,
                  STUMPAGE_RATE_EFFECTIVE_DATE,
                  a.application_date,
                  a.org_unit_no,
                  subtotal_value,
                  ISSUE_DATE,
                  SPECIES_GRADE_VOLUME,
                  TENDER_OPENING_DT,
                  a.worksheet_reference_type_code,
                  APPRAISAL_CATEGORY_CODE
              )
            where
              row_num = 1
          )
      )
    group by
      PERMIT_APPLICATION_DATE,
      export_scale_detail_id,
      application_number,
      org_unit_no,
      "PACKAGE",
      TIMBER_MARK,
      SPECIES,
      GRADE,
      VOLUME,
      PERMIT,
      AMV,
      AMV_DATE,
      FILE_TYPE,
      APPRAISAL_STATUS,
      APPRAISAL_METHOD,
      MULTIPLICATION_FACTOR,
      FIL,
      EWB,
      timber_mark_issue_date,
      tender_opening_dt,
      worksheet_reference_type_code,
      BLANKET_ROAD_MARK,
      APPRAISAL_CATEGORY_CODE,
      FRZ,
      QUERY_SECTION
    ORDER BY
      "PACKAGE",
      TIMBER_MARK,
      SPECIES,
      GRADE,
      PERMIT_APPLICATION_DATE,
      PERMIT,
      AMV_DATE,
      FILE_TYPE,
      APPRAISAL_STATUS,
      APPRAISAL_METHOD,
      FIL,
      EWB,
      TIMBER_MARK_ISSUE_DATE,
      worksheet_reference_type_code
  )
WHERE
  row_num = 1
),
permit_facts AS (
  SELECT
    epd.export_permit_detail_number AS permit_number,
    epd.export_permit_status_code AS status_code,
    epd.application_date,
    epd.export_country_code AS country_code,
    epd.permit_override_fee_ind AS override_ind,
    epd.override_fee,
    epd.org_unit_no,
    epd.update_userid,
    epd.update_timestamp,
    ee.export_exemption_type_code AS exemption_type,
    (SELECT MAX(r.fixed_exemption_rate) FROM THE.EXPORT_EXEMPTION_RATE r
      WHERE r.exemption_number = epd.exemption_number) AS exemption_rate,
    (SELECT COUNT(*) FROM THE.EXPORT_EXEMPTION_RATE r
      WHERE r.exemption_number = epd.exemption_number) AS exemption_rate_rows,
    (SELECT COUNT(*) FROM THE.FEE_IN_LIEU_PERCENT filp
      WHERE NVL(epd.export_permit_issue_date, SYSDATE) > filp.effective_date) AS fil_admin_rows
  FROM scope s
  JOIN THE.EXPORT_PERMIT_DETAIL epd ON epd.export_permit_detail_number = s.permit_number
  LEFT JOIN THE.EXPORT_EXEMPTION ee ON ee.exemption_number = epd.exemption_number
),
line_flags AS (
  SELECT
    c.*,
    pf.status_code, pf.application_date, pf.country_code, pf.override_ind, pf.override_fee,
    pf.exemption_type, pf.exemption_rate,
    eea.export_product_type_code AS product_type,
    eea.export_growth_type_code AS application_growth_type,
    TO_DATE(c.permit_application_date, 'YYYY-MM-DD') AS fee_date,
    CASE WHEN pf.org_unit_no IN (1835, 1909, 1910)
           OR (pf.org_unit_no = 1908 AND c.grade NOT IN ('1', '2', '3', '4', '5', '6'))
         THEN 'Y' ELSE 'N' END AS two_eleven_region,
    CASE WHEN pf.exemption_type = 'B' AND pf.exemption_rate_rows > 0 THEN 'Y' ELSE 'N' END AS fixed_rate,
    -- Rows that make the proc raise, so the whole permit's recalc rolls back.
    CASE
      WHEN pf.exemption_type IS NULL OR eea.application_number IS NULL THEN 'Y'
      WHEN c.fil = 'ERR'
           AND (pf.org_unit_no IN (1835, 1909, 1910)
                OR (pf.org_unit_no = 1908 AND c.grade NOT IN ('1', '2', '3', '4', '5', '6')))
           AND ((pf.exemption_type = 'M' AND TO_DATE(c.permit_application_date, 'YYYY-MM-DD') >= DATE '2024-06-27')
                OR (pf.exemption_type <> 'B' AND NVL(pf.country_code, '-') <> 'CA'))
        THEN 'Y'
      ELSE 'N' END AS legacy_error
  FROM cur c
  JOIN permit_facts pf ON pf.permit_number = TO_NUMBER(c.permit)
  LEFT JOIN THE.EXPORT_EXEMPTION_APPLICATION eea ON eea.application_number = c.application_number
),
error_permits AS (
  SELECT TO_NUMBER(permit) AS permit_number FROM line_flags WHERE legacy_error = 'Y'
  UNION
  -- The proc's first SELECT INTO finds no fee-in-lieu % row and raises before its loop.
  SELECT permit_number FROM permit_facts WHERE fil_admin_rows = 0
  UNION
  -- The proc's NUMBER(5) loop counter overflows on the 99,999th line.
  SELECT TO_NUMBER(permit) FROM line_flags GROUP BY permit HAVING COUNT(*) >= 99999
),
-- The proc calls the policy fee function for every line before a fixed rate replaces it, so an
-- overflow there (ORA-06502) still fails the save. Materialized so the call is never skipped.
line_policy_fees AS (
  SELECT /*+ materialize */
    f.*,
    CASE
      WHEN f.two_eleven_region = 'Y' AND f.exemption_type = 'M' AND f.fee_date >= DATE '2024-06-27'
        THEN THE.LEXIS_POLICY.GET_TWO_ELEVEN_FEE(f.fee_date, f.product_type, f.volume, f.org_unit_no,
               f.species, f.grade, f.application_growth_type, f.fil, f.multiplication_factor)
      ELSE THE.LEXIS_POLICY.GET_2004_FEE(f.fee_date, f.product_type, f.volume, f.org_unit_no,
               f.species, f.grade, f.application_growth_type)
    END AS policy_fee
  FROM line_flags f
  WHERE TO_NUMBER(f.permit) NOT IN (SELECT permit_number FROM error_permits)
),
line_fees AS (
  SELECT
    p.*,
    CASE WHEN p.fixed_rate = 'Y' THEN ROUND(p.exemption_rate * p.volume, 2) ELSE p.policy_fee END AS line_fee
  FROM line_policy_fees p
),
expected_all AS (
  SELECT
    'LINE' AS kind,
    TO_NUMBER(l.permit) AS permit_number,
    l.export_scale_detail_id AS item_key,
    CASE WHEN l.fixed_rate = 'Y' THEN l.exemption_rate
         WHEN l.amv = 'ERR' THEN NULL
         ELSE TO_NUMBER(TRIM(l.amv), '999999.99') END AS amv,
    CASE WHEN l.two_eleven_region = 'Y' AND NVL(l.exemption_type, '-') <> 'B'
         THEN CASE WHEN l.grade = 'Z' THEN NULL
                   WHEN l.country_code = 'CA' THEN NULL
                   ELSE TO_NUMBER(TRIM(l.ewb), '99999.99') END END AS ewb,
    CASE WHEN l.two_eleven_region = 'Y' AND NVL(l.exemption_type, '-') <> 'B'
         THEN CASE WHEN l.fil = 'N/A' THEN NULL
                   WHEN l.country_code = 'CA' THEN NULL
                   ELSE TO_NUMBER(l.fil) END END AS fil,
    CASE WHEN l.two_eleven_region = 'Y'
         THEN CASE WHEN l.country_code = 'CA' THEN NULL
                   ELSE TO_NUMBER(l.multiplication_factor) END END AS mf,
    CASE WHEN l.override_ind = 'Y' THEN NULL
         WHEN l.country_code = 'CA' THEN NULL
         WHEN l.fee_date < DATE '2024-06-27' THEN NULL
         ELSE l.line_fee END AS fee,
    CASE WHEN l.fixed_rate = 'Y' AND esd.exemption_override_rate <> l.exemption_rate
         THEN l.exemption_rate ELSE esd.exemption_override_rate END AS override_rate
  FROM line_fees l
  JOIN THE.EXPORT_SCALE_DETAIL esd ON esd.export_scale_detail_id = l.export_scale_detail_id
  UNION ALL
  SELECT
    'PACKAGE', TO_NUMBER(l.permit), l."PACKAGE",
    NULL, NULL, NULL, NULL,
    CASE WHEN l.application_date < DATE '2024-06-27' THEN NULL
         WHEN l.override_ind = 'Y' THEN NULL
         WHEN l.country_code = 'CA' THEN NULL
         ELSE SUM(l.line_fee) END,
    NULL
  FROM line_fees l
  GROUP BY l.permit, l."PACKAGE", l.application_date, l.override_ind, l.country_code
  UNION ALL
  SELECT
    'PERMIT', pf.permit_number, TO_CHAR(pf.permit_number),
    NULL, NULL, NULL, NULL,
    CASE WHEN pf.application_date < DATE '2024-06-27' THEN NULL
         WHEN t.permit_number IS NULL THEN 0
         WHEN pf.country_code = 'CA' THEN NULL
         WHEN pf.override_ind = 'Y' THEN pf.override_fee
         ELSE t.fee_total END,
    NULL
  FROM permit_facts pf
  LEFT JOIN (SELECT TO_NUMBER(permit) AS permit_number, SUM(line_fee) AS fee_total
             FROM line_fees GROUP BY TO_NUMBER(permit)) t
    ON t.permit_number = pf.permit_number
  WHERE pf.permit_number NOT IN (SELECT permit_number FROM error_permits)
)

SELECT e.kind, e.item_key, e.amv, e.ewb, e.fil, e.mf, e.fee,
       CASE WHEN e.kind = 'LINE' AND pf.exemption_type = 'B' AND pf.exemption_rate_rows > 0
            THEN pf.exemption_rate END AS override_rate,
       pf.update_userid, pf.update_timestamp, CAST(NULL AS VARCHAR2(30)) AS error_detail
FROM expected_all e
JOIN permit_facts pf ON pf.permit_number = e.permit_number
UNION ALL
SELECT 'ERROR', f.export_scale_detail_id, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, f.timber_mark
FROM line_flags f
WHERE f.legacy_error = 'Y'
UNION ALL
SELECT 'ERROR', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'FEE_IN_LIEU_PERCENT'
FROM permit_facts
WHERE fil_admin_rows = 0
UNION ALL
SELECT 'ERROR', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'LINE_LIMIT'
FROM line_flags
HAVING COUNT(*) >= 99999
