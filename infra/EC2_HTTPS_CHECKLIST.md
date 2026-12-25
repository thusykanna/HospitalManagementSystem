# EC2 and HTTPS preflight

Use this checklist before a separately approved cloud demo. Day 05 runs
locally. Leave items unchecked until someone verifies them in the target
environment. Use fictional data throughout.

## Cost and ownership

- [ ] Record who owns the demo, AWS account, region, budget, start time and
      teardown deadline. Agree on a spending limit before provisioning.
- [ ] Estimate instance hours, attached storage, snapshots, public IPv4,
      database hours and storage, DNS, logs and outbound traffic. Include NAT
      gateways if planned. Use the [AWS calculator](https://calculator.aws/),
      [EC2 rates](https://aws.amazon.com/ec2/pricing/on-demand/),
      [VPC rates](https://aws.amazon.com/vpc/pricing/) and
      [RDS PostgreSQL rates](https://aws.amazon.com/rds/postgresql/pricing/)
      for the selected region. Confirm any credits in the account.
- [ ] Configure [AWS Budgets](https://docs.aws.amazon.com/cost-management/latest/userguide/budgets-managing-costs.html)
      for actual and forecast spend. Confirm the recipients. Alerts can
      arrive late, so set a separate reminder to shut down the demo.
- [ ] Tag resources with the project, owner and expiry. Keep a list of IDs
      and expected charges for the final billing check.

## Access and network

- [ ] Use a least-privilege role for the instance and MFA for human access.
      Keep long-lived AWS keys out of the repo, frontend, images and CI.
      Review [AWS IAM practices](https://docs.aws.amazon.com/IAM/latest/UserGuide/best-practices.html).
- [ ] Review [EC2 security group rules](https://docs.aws.amazon.com/AWSEC2/latest/UserGuide/security-group-rules-reference.html)
      for IPv4 and IPv6. Allow public TCP 80 and 443 to Caddy only. Keep SSH
      closed if possible. If needed, restrict it to a trusted operator address
      and remove the rule after use.
- [ ] Keep API port 8080, Vite, Mailpit and PostgreSQL off the public network.
      Use private database connectivity and allow TCP 5432 only from the app
      security group. Check the [RDS security group guide](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/Overview.RDSSecurityGroups.html).
- [ ] Disable demo seed flags and the local Spring profile. Supply fresh
      runtime secrets through the approved secret store. Check that logs omit
      credentials, tokens, patient details and request bodies.

## HTTPS and routing

- [ ] Point the demo hostname at the intended host. Check both A and any
      AAAA records. Confirm ports 80 and 443 reach Caddy. Persist its writable
      data directory across restarts for [automatic HTTPS](https://caddyserver.com/docs/automatic-https).
- [ ] Verify HTTP redirects to HTTPS, the certificate matches the hostname,
      the browser trusts the chain, and the page loads without mixed content.
      Keep certificate verification enabled.
- [ ] Test a direct visit to `/hospitals`. Check that the JavaScript and CSS
      load and `/api/public/hospitals` returns JSON. Confirm an anonymous
      request to `/api/auth/me` is rejected. Verify that API errors stay API
      responses instead of returning the frontend HTML.
- [ ] Check service readiness without exposing detailed management endpoints.
      Verify persistence across restart and rehearse recovery using demo data.

## Close the demo

- [ ] Confirm scope with the owner and preserve required backups before
      deleting anything. Remove only approved disposable resources.
- [ ] Check the resource inventory for remaining volumes, snapshots, public
      IP addresses, databases, gateways and DNS records. Stopping compute
      alone can leave [storage charges](https://docs.aws.amazon.com/AWSEC2/latest/UserGuide/Stop_Start.html).
- [ ] Recheck billing after usage reports update, record outstanding costs,
      and revoke temporary access.
